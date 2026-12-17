package dev.strikefx;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Real parabola with gravity, solved so that it lands exactly on the target after {@code ticks} ticks. */
public final class BallisticShot extends Shot {
    private final double g;
    private final int maxAge;
    private final Part[] model;
    private final Fx.Trail trail;
    private final Impact impact;
    private final Vec3d target;
    private final String sound;

    public BallisticShot(ServerWorld w, Vec3d start, Vec3d target, int ticks, double gravity, Part[] model,
                         Fx.Trail trail, String sound, double interceptChance, Impact impact) {
        super(w);
        this.g = gravity;
        this.maxAge = ticks;
        this.model = model;
        this.trail = trail;
        this.impact = impact;
        this.target = target;
        this.sound = sound;
        this.hostile = true;
        this.interceptChance = interceptChance;
        this.pos = start;
        double gsum = gravity * ticks * (ticks + 1) / 2.0;
        this.vel = new Vec3d((target.x - start.x) / ticks, (target.y - start.y + gsum) / ticks, (target.z - start.z) / ticks);
        this.dir = vel.normalize();
    }

    @Override
    public void tick() {
        if (dead) return;
        age++;
        Vec3d from = pos;
        vel = vel.subtract(0, g, 0);
        double len = vel.length();
        int steps = Math.max(1, (int) Math.ceil(len));

        if (age > 6 && vel.y < 0) {
            for (int i = 1; i <= steps; i++) {
                Vec3d p = from.add(vel.multiply(i / (double) steps));
                if (solidAt(p)) {
                    kill();
                    impact.hit(p);
                    return;
                }
            }
        }
        pos = from.add(vel);
        if (len > 1e-9) dir = vel.multiply(1.0 / len);

        show(model, dir);
        int marks = Math.min(steps, 4);
        for (int k = 1; k <= marks; k++) {
            Fx.trail(world, from.add(vel.multiply(k / (double) marks)), dir, trail);
        }
        if (sound != null && age % 6 == 0) Fx.sound(world, sound, pos, 3.5f, 0.7f);

        if (age >= maxAge) {
            kill();
            impact.hit(target);
        }
    }
}
