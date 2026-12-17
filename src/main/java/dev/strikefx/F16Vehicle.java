package dev.strikefx;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Rideable F-16. Arcade flight: the plane turns towards where the pilot looks.
 * W / S = throttle, Ctrl = afterburner, Space = fire missile, Shift = get out.
 * Never flies through blocks: slow contact = scrape / stop, fast contact = crash.
 */
public final class F16Vehicle extends Vehicle {
    private static final double MAX_SPEED = 3.0;     // blocks per tick (60 b/s), afterburner x1.45
    private static final int MAX_AMMO = 12;

    /** collision probes: right, up, forward */
    private static final double[][] PROBES = {
            {0, 0, 3.4}, {0, 0, 1.5}, {0, 0, 0}, {0, 0, -1.8}, {0, 0, -3.4},
            {2.4, 0, -0.7}, {-2.4, 0, -0.7}, {1.2, 0, -0.2}, {-1.2, 0, -0.2},
            {0, 0.8, 0.4}, {0, 1.4, -2.8}, {0, -0.7, 0.2}, {0, -0.7, -1.5}
    };

    private double speed, throttle;
    private int fireCd, ammo = MAX_AMMO, hudTick, reloadTick, soundTick;
    private boolean leftPylon;

    public F16Vehicle(ServerWorld w, Vec3d pos, float yaw) {
        super(w, pos, yaw);
    }

    @Override protected Part[] model() { return Models.F16; }
    @Override protected Vec3d seatOffset() { return new Vec3d(0, -1.0, 1.2); }
    @Override protected float hitWidth() { return 4.6f; }
    @Override protected float hitHeight() { return 2.6f; }
    @Override public String name() { return "F-16"; }

    @Override
    protected String controlsHint() {
        return "F-16: мышь = курс и высота, W/S = газ, Ctrl = форсаж, Пробел = ракета, Shift = выйти. "
                + "ВЗЛЁТ: держи W до конца, разгоняйся по земле ~3 сек (скорость 20+), потом потяни мышь вверх.";
    }

    // ------------------------------------------------------------------ collision

    /** 0 free, 1 solid, 2 chunk not loaded */
    private int check(Vec3d c, float yw, float pt) {
        double yr = Math.toRadians(yw), pr = Math.toRadians(pt);
        Vec3d f = new Vec3d(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
        Vec3d r = new Vec3d(-Math.cos(yr), 0, -Math.sin(yr));
        Vec3d u = r.crossProduct(f).normalize();
        boolean unloaded = false;
        for (double[] p : PROBES) {
            Vec3d w = c.add(r.multiply(p[0])).add(u.multiply(p[1])).add(f.multiply(p[2]));
            int k = probe(world, w);
            if (k == 1) return 1;
            if (k == 2) unloaded = true;
        }
        return unloaded ? 2 : 0;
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
            float oy = yaw, op = pitch;
            yaw = approachAngle(yaw, pilot.getYaw(), 3.4f);
            pitch = approach(pitch, MathHelper.clamp(pilot.getPitch(), -70f, 70f), 2.8f);
            if (check(pos, yaw, pitch) == 1) {
                // rotating on the ground (tail would touch): with enough speed the plane lifts off instead
                boolean ok = false;
                if (speed > 0.9) {
                    for (int k = 1; k <= 5 && !ok; k++) {
                        Vec3d up = pos.add(0, 0.25 * k, 0);
                        if (check(up, yaw, pitch) == 0) {
                            pos = up;
                            ok = true;
                        }
                    }
                }
                if (!ok) {
                    yaw = oy;
                    pitch = op;
                }
            }
            if (c.forward) throttle = Math.min(1.0, throttle + 0.025);
            if (c.back) throttle = Math.max(0.0, throttle - 0.035);
        } else {
            throttle = 0;
        }

        boolean burner = c != null && c.sprint && throttle > 0.5;
        double want = throttle * MAX_SPEED * (burner ? 1.45 : 1.0);
        speed += (want - speed) * (want > speed ? 0.035 : 0.05);
        if (c == null) speed *= 0.96;
        if (speed < 0.005) speed = 0;

        Vec3d vel = forward().multiply(speed);
        if (speed < 0.8) vel = vel.add(0, -(0.8 - speed) * 0.35, 0);   // too slow to fly: sinks
        move(vel);
        if (dead) return;

        effects(burner);
        weapons(c);
        hud();
        syncVisual();
    }

    private void move(Vec3d vel) {
        int steps = Math.max(1, (int) Math.ceil(vel.length()));
        Vec3d cur = pos;
        boolean blocked = false;
        for (int i = 1; i <= steps; i++) {
            Vec3d p = pos.add(vel.multiply(i / (double) steps));
            int k = check(p, yaw, pitch);
            if (k == 1) {
                blocked = true;
                break;
            }
            if (k == 2) {                       // edge of the loaded world: brake instead of loading chunks
                speed *= 0.5;
                break;
            }
            cur = p;
        }
        if (!blocked) {
            pos = cur;
            return;
        }
        if (vel.y < -0.9) {                     // nose / belly first at high sink rate
            pos = cur;
            crash();
            return;
        }
        Vec3d slide = cur.add(vel.x, 0, vel.z);
        if (check(slide, yaw, pitch) == 0) {    // scraping along the ground
            pos = slide;
            return;
        }
        pos = cur;
        if (speed > 1.5) {
            crash();
        } else {
            speed = 0;
            throttle = 0;
        }
    }

    private void crash() {
        Vec3d at = pos;
        ServerPlayerEntity p = pilot;
        remove();
        Destruction.strike(world, at, 5.0, 4.5f);
        if (p != null) p.sendMessage(Text.literal("Самолёт разбит"), true);
    }

    private void effects(boolean burner) {
        if (throttle > 0.05) {
            Vec3d tail = toWorld(0, 0, -4.4);
            Fx.particles(world, ParticleTypes.FLAME, tail.x, tail.y, tail.z, burner ? 5 : 2, .08, .08, .08, .02);
            if (speed > 1.0) Fx.particles(world, ParticleTypes.CLOUD, tail.x, tail.y, tail.z, 1, .1, .1, .1, .004);
            if (++soundTick % 6 == 0) Fx.sound(world, "entity.firework_rocket.launch", pos, 2.5f + (float) throttle * 2f, 0.5f);
        }
    }

    private void weapons(Controls c) {
        if (fireCd > 0) fireCd--;
        if (c != null && c.jump && fireCd == 0 && ammo > 0) {
            Vec3d look = pilot.getRotationVec(1.0f);
            double side = leftPylon ? -1.9 : 1.9;
            leftPylon = !leftPylon;
            Vec3d from = toWorld(side, -0.4, 0.8);
            Shots.add(new AirMissile(world, from, look, Math.max(1.8, speed + 1.0), pilot));
            ammo--;
            fireCd = 12;
        }
        // rearm on the ground
        boolean parked = speed < 0.1 && check(pos.add(0, -0.3, 0), yaw, pitch) == 1;
        if (parked && ammo < MAX_AMMO && ++reloadTick >= 20) {
            reloadTick = 0;
            ammo++;
        }
    }

    private void hud() {
        if (pilot == null || ++hudTick % 4 != 0) return;
        String s = String.format("Газ %d%%   Скорость %d   Высота %d   Ракет %d/%d",
                (int) (throttle * 100), (int) (speed * 20), (int) pos.y, ammo, MAX_AMMO);
        pilot.sendMessage(Text.literal(s), true);
    }
}
