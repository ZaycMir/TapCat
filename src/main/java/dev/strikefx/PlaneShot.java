package dev.strikefx;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** F-16 fly-over that drops a bomb 95 blocks before the target. */
public final class PlaneShot extends Shot {
    private static final double SPEED = 5.5;       // blocks per tick (110 b/s)
    private static final double ALT = 46;
    private static final int PASS_TICK = 55;

    private final Vec3d target, flyDir;
    private final Impact bombImpact;
    private boolean dropped;

    public PlaneShot(ServerWorld w, Vec3d target, Vec3d flyDir, Impact bombImpact) {
        super(w);
        this.target = target;
        this.flyDir = flyDir;
        this.bombImpact = bombImpact;
        this.dir = flyDir;
        this.hostile = false;
        this.pos = at(0);
    }

    private Vec3d at(int tick) {
        return target.add(flyDir.multiply(SPEED * (tick - PASS_TICK))).add(0, ALT, 0);
    }

    @Override
    public void tick() {
        if (dead) return;
        age++;
        pos = at(age);
        double horiz = Math.hypot(pos.x - target.x, pos.z - target.z);

        if (horiz < 125 || vis != null) show(Models.F16, flyDir);
        if (horiz < 160) {
            Fx.trail(world, pos, flyDir, Fx.Trail.PLANE);
            if (age % 5 == 0) Fx.sound(world, "entity.firework_rocket.launch", pos, 5.0f, 0.5f);
        }

        if (!dropped && age >= PASS_TICK - (int) (95 / SPEED)) {
            dropped = true;
            Vec3d from = pos.add(0, -1.2, 0);
            Fx.sound(world, "block.piston.extend", pos, 3f, 0.6f);
            Shots.add(new BallisticShot(world, from, target, 34, 0.075, Models.INTERCEPTOR,
                    Fx.Trail.ROCKET, "entity.firework_rocket.launch", 0.25, bombImpact));
        }
        if (age > PASS_TICK * 2 + 10) kill();
    }
}
