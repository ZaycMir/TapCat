package dev.strikefx;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Random;

/**
 * Tank / BTR. Hull, turret and gun are three separate model groups, so the turret and the gun turn
 * independently (the turret follows the pilot's mouse, the gun follows the pilot's pitch).
 * W/S drive, A/D steer the hull, Space fires, Shift = get out.
 */
public final class GroundVehicle extends Vehicle {
    public record Spec(String name, Part[] hull, Part[] turret, Part[] gun, double halfW, double halfL,
                       double maxFwd, double maxBack, double accel, float turnRate, float turretRate,
                       float gunMin, float gunMax, Vec3d turretPivot, Vec3d gunPivot, double muzzle,
                       boolean cannon, int maxAmmo, String hint) {}

    public static final Spec TANK = new Spec("Танк", Models.TANK_HULL, Models.TANK_TURRET, Models.TANK_GUN,
            1.75, 3.2, 0.34, 0.18, 0.018, 1.8f, 2.8f, -16f, 8f,
            new Vec3d(0, 1.35, -0.2), new Vec3d(0, 0.45, 1.45), 4.7, true, 30,
            "Танк: W/S = вперёд/назад, A/D = поворот корпуса, мышь = башня и пушка, Пробел = выстрел, Shift = выйти.");

    public static final Spec BTR = new Spec("БТР", Models.BTR_HULL, Models.BTR_TURRET, Models.BTR_GUN,
            1.4, 3.5, 0.5, 0.25, 0.025, 2.4f, 4.5f, -25f, 15f,
            new Vec3d(0, 2.0, 0.9), new Vec3d(0, 0.3, 0.7), 2.5, false, 400,
            "БТР: W/S = вперёд/назад, A/D = поворот, мышь = башня и пулемёт, держи Пробел = огонь, Shift = выйти.");

    private static final Random RNG = new Random();

    private final Spec spec;
    private double speed, vy;
    private float turretYaw, gunPitch;
    private double recoil;
    private int reloadCd, fireCd, hudTick, reloadTick, ammo;
    private Visual turretVis, gunVis;

    public GroundVehicle(ServerWorld w, Vec3d pos, float yaw, Spec spec) {
        super(w, pos, yaw);
        this.spec = spec;
        this.turretYaw = yaw;
        this.ammo = spec.maxAmmo();
    }

    @Override protected Part[] model() { return spec.hull(); }
    @Override protected Vec3d seatOffset() { return Vec3d.ZERO; }
    @Override protected float hitWidth() { return (float) (spec.halfW() * 2 + 0.6); }
    @Override protected float hitHeight() { return 2.6f; }
    @Override public String name() { return spec.name(); }
    @Override protected String controlsHint() { return spec.hint(); }
    @Override protected double hitboxBaseY() { return pos.y; }

    // ------------------------------------------------------------------ geometry

    private Vec3d turretWorld() {
        return toWorld(spec.turretPivot().x, spec.turretPivot().y, spec.turretPivot().z);
    }

    private Vec3d gunWorld() {
        Vec3d t = turretWorld();
        double ty = Math.toRadians(turretYaw);
        Vec3d f = new Vec3d(-Math.sin(ty), 0, Math.cos(ty));
        Vec3d r = new Vec3d(-Math.cos(ty), 0, -Math.sin(ty));
        return t.add(r.multiply(spec.gunPivot().x)).add(0, spec.gunPivot().y, 0).add(f.multiply(spec.gunPivot().z));
    }

    private Vec3d gunDir() {
        double y = Math.toRadians(turretYaw), p = Math.toRadians(gunPitch);
        return new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    @Override
    protected Vec3d seatWorld() {
        Vec3d t = turretWorld();
        double ty = Math.toRadians(turretYaw);
        return t.add(0, -0.3, 0).add(new Vec3d(-Math.sin(ty), 0, Math.cos(ty)).multiply(-0.3));
    }

    // ------------------------------------------------------------------ terrain / collision

    private double groundAt(double x, double z, double fromY) {
        int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
        int y0 = MathHelper.floor(fromY);
        for (int y = y0; y >= y0 - 8; y--) {
            BlockPos bp = new BlockPos(bx, y, bz);
            if (!world.isChunkLoaded(bp)) return Double.NaN;
            BlockState st = world.getBlockState(bp);
            if (!st.getCollisionShape(world, bp).isEmpty()) return y + 1.0;
        }
        return y0 - 8;
    }

    private double[] horizontal(Vec3d base, float yawDeg, double side, double fwd) {
        double yr = Math.toRadians(yawDeg);
        double fx = -Math.sin(yr), fz = Math.cos(yr), rx = -Math.cos(yr), rz = -Math.sin(yr);
        return new double[]{base.x + rx * side + fx * fwd, base.z + rz * side + fz * fwd};
    }

    private double maxGround(Vec3d base, float yawDeg, double fromY) {
        double hw = spec.halfW(), hl = spec.halfL();
        double[][] pts = {{hw, hl}, {-hw, hl}, {hw, -hl}, {-hw, -hl}, {0, 0}, {hw, 0}, {-hw, 0}, {0, hl}, {0, -hl}};
        double best = Double.NEGATIVE_INFINITY;
        for (double[] p : pts) {
            double[] xz = horizontal(base, yawDeg, p[0], p[1]);
            double g = groundAt(xz[0], xz[1], fromY);
            if (Double.isNaN(g)) return Double.NaN;
            best = Math.max(best, g);
        }
        return best;
    }

    /** walls / trees: solid blocks around the hull at knee and chest height */
    private boolean blocked(Vec3d base, float yawDeg) {
        double hw = spec.halfW(), hl = spec.halfL();
        double[][] pts = {{hw, hl}, {-hw, hl}, {hw, -hl}, {-hw, -hl}, {0, hl}, {0, -hl}, {hw, 0}, {-hw, 0}};
        for (double h : new double[]{0.6, 1.5}) {
            for (double[] p : pts) {
                double[] xz = horizontal(base, yawDeg, p[0], p[1]);
                if (probe(world, new Vec3d(xz[0], base.y + h, xz[1])) == 1) return true;
            }
        }
        return false;
    }

    private static float approach(float cur, float target, float step) {
        return cur + MathHelper.clamp(target - cur, -step, step);
    }

    private static float approachAngle(float cur, float target, float step) {
        return cur + MathHelper.clamp(MathHelper.wrapDegrees(target - cur), -step, step);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        if (dead) return;
        refreshPilot();
        Controls c = pilot != null ? Controls.of(pilot) : null;

        if (c != null) {
            float turn = 0;
            if (c.left) turn -= spec.turnRate();
            if (c.right) turn += spec.turnRate();
            if (turn != 0) {
                float ny = yaw + turn;
                if (!blocked(pos, ny)) yaw = ny;
            }
            if (c.forward) speed = Math.min(spec.maxFwd(), speed + spec.accel());
            else if (c.back) speed = Math.max(-spec.maxBack(), speed - spec.accel());
            else speed *= 0.82;

            turretYaw = approachAngle(turretYaw, pilot.getYaw(), spec.turretRate());
            gunPitch = approach(gunPitch, MathHelper.clamp(pilot.getPitch(), spec.gunMin(), spec.gunMax()), 1.8f);
        } else {
            speed *= 0.8;
        }
        if (Math.abs(speed) < 0.004) speed = 0;

        if (speed != 0) drive();
        settle();
        weapons(c);
        hud();
        syncVisual();
    }

    private void drive() {
        double yr = Math.toRadians(yaw);
        Vec3d target = pos.add(-Math.sin(yr) * speed, 0, Math.cos(yr) * speed);
        double g = maxGround(target, yaw, pos.y + 1.1);
        if (Double.isNaN(g) || g - pos.y > 1.05) {      // unloaded chunk or a wall higher than one block
            speed = 0;
            return;
        }
        double ny = Math.max(pos.y, g);
        Vec3d np = new Vec3d(target.x, ny, target.z);
        if (blocked(np, yaw)) {
            speed = 0;
            return;
        }
        pos = np;
        if (Math.abs(speed) > 0.05 && RNG.nextInt(3) == 0) {   // dust behind the tracks
            Vec3d back = toWorld(0, 0.2, -spec.halfL());
            Fx.particles(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, back.x, back.y, back.z, 0, 0, 0.03, 0, 1.0);
        }
    }

    /** fall down / snap up so the hull sits on the ground */
    private void settle() {
        double g = maxGround(pos, yaw, pos.y + 0.5);
        if (Double.isNaN(g)) return;
        if (pos.y > g + 0.01) {
            vy = Math.min(vy + 0.04, 1.0);
            pos = new Vec3d(pos.x, Math.max(g, pos.y - vy), pos.z);
        } else {
            vy = 0;
            if (pos.y < g && g - pos.y <= 1.05) pos = new Vec3d(pos.x, g, pos.z);
        }
    }

    // ------------------------------------------------------------------ weapons

    private void weapons(Controls c) {
        if (fireCd > 0) fireCd--;
        if (reloadCd > 0) reloadCd--;
        recoil *= 0.7;
        boolean trigger = c != null && c.jump;

        if (trigger) {
            if (spec.cannon()) {
                if (reloadCd == 0 && ammo > 0) fireCannon();
            } else if (fireCd == 0 && ammo > 0) {
                fireMg();
                fireCd = 2;
                ammo--;
            }
        } else if (spec.cannon()) {
            if (ammo < spec.maxAmmo() && ++reloadTick >= 40) {
                reloadTick = 0;
                ammo++;
            }
        } else {
            ammo = Math.min(spec.maxAmmo(), ammo + 3);
        }
    }

    private void fireCannon() {
        Vec3d dir = gunDir();
        Vec3d muzzle = gunWorld().add(dir.multiply(spec.muzzle()));
        Shots.add(new CannonShell(world, muzzle, dir, 4.5, 0.012, pilot, 4.0, 3.2f));
        ammo--;
        reloadCd = 40;
        recoil = 0.9;
        Fx.particles(world, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 12, .15, .15, .15, .06);
        Fx.particles(world, ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, .2, .2, .2, .04);
        Fx.particles(world, ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        Fx.sound(world, "entity.generic.explode", muzzle, 6f, 1.1f);
    }

    private void fireMg() {
        Vec3d dir = gunDir();
        Vec3d o = gunWorld().add(dir.multiply(spec.muzzle()));
        Vec3d d = dir.add((RNG.nextDouble() - 0.5) * 0.022, (RNG.nextDouble() - 0.5) * 0.022, (RNG.nextDouble() - 0.5) * 0.022).normalize();
        recoil = 0.12;
        Fx.particles(world, ParticleTypes.FLAME, o.x, o.y, o.z, 2, .05, .05, .05, .03);
        Fx.sound(world, "entity.arrow.shoot", o, 3f, 1.7f);

        for (double t = 1; t <= 90; t += 1.0) {
            Vec3d p = o.add(d.multiply(t));
            BlockPos bp = BlockPos.ofFloored(p);
            if (!world.isChunkLoaded(bp)) break;
            BlockState st = world.getBlockState(bp);
            if (!st.getCollisionShape(world, bp).isEmpty()) {
                Fx.particles(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, st), p.x, p.y, p.z, 8, .15, .15, .15, .1);
                Fx.particles(world, ParticleTypes.CRIT, p.x, p.y, p.z, 5, .1, .1, .1, .2);
                break;
            }
            Box box = new Box(p.x - 0.6, p.y - 0.6, p.z - 0.6, p.x + 0.6, p.y + 0.6, p.z + 0.6);
            List<Entity> list = world.getOtherEntities(pilot, box,
                    e -> e instanceof net.minecraft.entity.LivingEntity && !(e instanceof ArmorStandEntity) && e.isAlive());
            if (!list.isEmpty()) {
                for (Entity e : list) e.damage(world, world.getDamageSources().playerAttack(pilot), 5.0f);
                Fx.particles(world, ParticleTypes.CRIT, p.x, p.y, p.z, 6, .2, .2, .2, .2);
                break;
            }
            if (((int) t) % 3 == 0) Fx.particles(world, ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private void hud() {
        if (pilot == null || ++hudTick % 4 != 0) return;
        String s = String.format("%s   Скорость %d   Башня %d°   %s %d/%d", spec.name(), (int) (Math.abs(speed) * 20),
                (int) MathHelper.wrapDegrees(turretYaw - yaw), spec.cannon() ? "Снарядов" : "Патронов", ammo, spec.maxAmmo());
        pilot.sendMessage(Text.literal(s), true);
    }

    // ------------------------------------------------------------------ visuals

    @Override
    protected void syncVisual() {
        super.syncVisual();
        if (!world.isChunkLoaded(BlockPos.ofFloored(pos))) return;

        Vec3d tw = turretWorld();
        if (turretVis == null || !turretVis.valid()) {
            if (turretVis != null) turretVis.remove();
            turretVis = new Visual(world, spec.turret(), tw, turretYaw, 0f);
        } else {
            turretVis.move(tw, turretYaw, 0f);
        }

        Vec3d gw = gunWorld().subtract(gunDir().multiply(recoil));
        if (gunVis == null || !gunVis.valid()) {
            if (gunVis != null) gunVis.remove();
            gunVis = new Visual(world, spec.gun(), gw, turretYaw, gunPitch);
        } else {
            gunVis.move(gw, turretYaw, gunPitch);
        }
    }

    @Override
    public void remove() {
        if (turretVis != null) turretVis.remove();
        if (gunVis != null) gunVis.remove();
        turretVis = null;
        gunVis = null;
        super.remove();
    }
}
