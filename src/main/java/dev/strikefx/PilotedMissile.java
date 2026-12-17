package dev.strikefx;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * A missile / drone the player sits in and steers: mouse = heading, W/S = speed, Space = detonate.
 * On impact (or when the pilot gets out) the pilot is put back where he launched from.
 */
public final class PilotedMissile extends Shot {

    public enum Kind {
        CRUISE("Крылатая ракета", Models.CRUISE, Fx.Trail.CRUISE, 3.0, 1.5, 3.6, 3.2, 6.5, 5f, 1.9, "entity.firework_rocket.launch", 0.8f, 0.7),
        BALLISTIC("Баллистическая ракета", Models.BALLISTIC, Fx.Trail.BALLISTIC, 7.0, 5.0, 9.0, 3.0, 11.0, 9f, 3.4, "entity.firework_rocket.launch", 0.6f, 0.25),
        FPV("FPV-дрон", Models.FPV, Fx.Trail.FPV, 1.6, 0.6, 2.4, 10.0, 3.5, 3f, 0.2, "entity.bee.loop_aggressive", 1.8f, 0.55),
        SHAHED("Шахед", Models.SHAHED, Fx.Trail.SHAHED, 2.0, 1.2, 2.6, 2.5, 5.5, 4f, 2.2, "entity.bee.loop", 0.6f, 0.75),
        HIMARS("Ракета ХАЙМАРС", Models.ROCKET, Fx.Trail.ROCKET, 4.5, 3.0, 6.0, 5.0, 6.5, 5f, 2.5, "entity.firework_rocket.launch", 0.7f, 0.3);

        final String title;
        final Part[] model;
        final Fx.Trail trail;
        final double speed, min, max, turn, radius;
        final float power;
        final double seatFwd;
        final String sound;
        final float soundPitch;
        final double chance;

        Kind(String title, Part[] model, Fx.Trail trail, double speed, double min, double max, double turn,
             double radius, float power, double seatFwd, String sound, float soundPitch, double chance) {
            this.title = title;
            this.model = model;
            this.trail = trail;
            this.speed = speed;
            this.min = min;
            this.max = max;
            this.turn = turn;
            this.radius = radius;
            this.power = power;
            this.seatFwd = seatFwd;
            this.sound = sound;
            this.soundPitch = soundPitch;
            this.chance = chance;
        }
    }

    private final Kind kind;
    private final ServerPlayerEntity pilot;
    private final Vec3d origin;
    private final float originYaw, originPitch;
    private ArmorStandEntity seat;
    private double speed;
    private boolean boarded, released;
    private int hudTick;

    public static void launch(ServerWorld w, Kind k, ServerPlayerEntity p) {
        for (Shot s : Shots.all()) {
            if (s instanceof PilotedMissile pm && pm.pilot == p && !pm.dead) {
                p.sendMessage(Text.literal("Ты уже в управлении. Пробел = подрыв"), true);
                return;
            }
        }
        Shots.add(new PilotedMissile(w, k, p));
    }

    private PilotedMissile(ServerWorld w, Kind k, ServerPlayerEntity p) {
        super(w);
        this.kind = k;
        this.pilot = p;
        this.speed = k.speed;
        this.origin = p.getPos();
        this.originYaw = p.getYaw();
        this.originPitch = p.getPitch();
        this.dir = p.getRotationVec(1.0f).normalize();
        this.pos = p.getEyePos().add(dir.multiply(1.5));
        this.hostile = true;
        this.interceptChance = k.chance;

        try {
            seat = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
            NbtCompound n = new NbtCompound();
            n.putBoolean("Marker", true);
            n.putBoolean("Invisible", true);
            n.putBoolean("NoGravity", true);
            seat.readNbt(n);
            seat.addCommandTag(Visual.TAG);
            seat.setInvulnerable(true);
            Vec3d sp = seatPos();
            seat.setPosition(sp.x, sp.y, sp.z);
            if (w.spawnEntity(seat)) Visual.LIVE.add(seat);
        } catch (Throwable t) {
            StrikeFxMod.LOGGER.error("Could not create missile seat", t);
        }
        p.setInvulnerable(true);
        Fx.sound(w, k.sound, pos, 6f, k.soundPitch);
        Fx.sound(w, "entity.generic.explode", pos, 3f, 1.6f);
        p.sendMessage(Text.literal(k.title + ": мышь = курс, W/S = скорость, Пробел = подрыв, Shift = подорвать и выйти"), false);
    }

    private Vec3d seatPos() {
        return pos.add(dir.multiply(kind.seatFwd)).subtract(0, 1.62, 0);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        if (dead) return;
        age++;
        if (age < 3) return;                       // let the seat entity get tracked first

        if (!boarded) {
            boarded = seat != null && !seat.isRemoved() && pilot.startRiding(seat, true);
            if (!boarded && age > 15) kill();
            return;
        }
        if (pilot.isRemoved() || pilot.getVehicle() != seat) {   // Shift or disconnect
            detonate();
            return;
        }

        Controls c = Controls.of(pilot);
        if (c.jump) {
            detonate();
            return;
        }

        steer(pilot.getRotationVec(1.0f).normalize());
        if (c.forward) speed = Math.min(kind.max, speed + kind.speed * 0.03);
        if (c.back) speed = Math.max(kind.min, speed - kind.speed * 0.04);

        Vec3d from = pos;
        Vec3d move = dir.multiply(speed);
        int steps = Math.max(1, (int) Math.ceil(speed));
        for (int i = 1; i <= steps; i++) {
            Vec3d p = from.add(move.multiply(i / (double) steps));
            BlockPos bp = BlockPos.ofFloored(p);
            if (!world.isChunkLoaded(bp)) {                      // edge of the loaded world: signal lost
                pos = from.add(move.multiply((i - 1) / (double) steps));
                pilot.sendMessage(Text.literal("Связь потеряна"), true);
                detonate();
                return;
            }
            if ((age > 4 && solidAt(p)) || entityAt(p)) {
                pos = p;
                detonate();
                return;
            }
        }
        pos = from.add(move);
        vel = move;

        Vec3d sp = seatPos();
        if (seat != null && !seat.isRemoved()) seat.setPosition(sp.x, sp.y, sp.z);

        show(kind.model, dir);
        int marks = Math.min(steps, 3);
        for (int k = 1; k <= marks; k++) {
            Fx.trail(world, from.add(move.multiply(k / (double) marks)), dir, kind.trail);
        }
        if (age % 6 == 0) Fx.sound(world, kind.sound, pos, 3.0f, kind.soundPitch);

        if (++hudTick % 3 == 0) {
            String s = String.format("%s   Скорость %d   Высота %d   От старта %d м   [Пробел] подрыв",
                    kind.title, (int) (speed * 20), (int) pos.y, (int) pos.distanceTo(origin));
            pilot.sendMessage(Text.literal(s), true);
        }
        if (age > 700) detonate();
    }

    /** turn the heading towards {@code want}, at most {@code kind.turn} degrees per tick */
    private void steer(Vec3d want) {
        double dot = MathHelper.clamp(dir.dotProduct(want), -1.0, 1.0);
        double angle = Math.acos(dot);
        double max = Math.toRadians(kind.turn);
        if (angle <= max || angle < 1e-6) {
            dir = want;
            return;
        }
        double sa = Math.sin(angle);
        if (sa < 1e-6) {                        // exactly backwards: nudge sideways
            dir = dir.add(0, 0.05, 0).normalize();
            return;
        }
        dir = dir.multiply(Math.sin(angle - max) / sa).add(want.multiply(Math.sin(max) / sa)).normalize();
    }

    private boolean entityAt(Vec3d p) {
        Box b = new Box(p.x - 1.0, p.y - 1.0, p.z - 1.0, p.x + 1.0, p.y + 1.0, p.z + 1.0);
        List<Entity> list = world.getOtherEntities(pilot, b,
                e -> e instanceof LivingEntity && !(e instanceof ArmorStandEntity) && e.isAlive() && e.getVehicle() != pilot);
        return !list.isEmpty();
    }

    // ------------------------------------------------------------------ end

    private void detonate() {
        Vec3d at = pos;
        kill();
        Destruction.strike(world, at, kind.radius, kind.power);
    }

    @Override
    public void shotDown() {
        kill();
    }

    @Override
    public void kill() {
        releasePilot();
        super.kill();
    }

    /** get out, go back to the launch place, a little protection from our own blast */
    private void releasePilot() {
        if (released) return;
        released = true;
        try {
            if (pilot.getVehicle() == seat) pilot.stopRiding();
            if (!pilot.isRemoved()) {
                pilot.networkHandler.requestTeleport(origin.x, origin.y, origin.z, originYaw, originPitch);
                pilot.sendMessage(Text.literal("Связь прервана"), true);
            }
        } catch (Throwable t) {
            StrikeFxMod.LOGGER.warn("Could not return the pilot", t);
        }
        if (seat != null) {
            seat.discard();
            Visual.LIVE.remove(seat);
        }
        Tasks.later(60, () -> pilot.setInvulnerable(false));
    }
}
