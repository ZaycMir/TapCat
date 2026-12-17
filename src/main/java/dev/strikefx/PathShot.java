package dev.strikefx;

import net.minecraft.util.math.Vec3d;
import net.minecraft.server.world.ServerWorld;

/** Flies along a parametric path (u from 0 to 1) at a constant speed. */
public final class PathShot extends Shot {
    public interface Path {
        Vec3d at(double u);
    }

    private final Path path;
    private final Part[] model;
    private final double speed;
    private final Fx.Trail trail;
    private final Impact impact;
    private final String sound;
    private final float soundPitch;
    private double u;

    public PathShot(ServerWorld w, Path path, Part[] model, double speedPerTick, Fx.Trail trail,
                    String sound, float soundPitch, double interceptChance, Impact impact) {
        super(w);
        this.path = path;
        this.model = model;
        this.speed = speedPerTick;
        this.trail = trail;
        this.sound = sound;
        this.soundPitch = soundPitch;
        this.impact = impact;
        this.hostile = true;
        this.interceptChance = interceptChance;
        this.pos = path.at(0);
        Vec3d n = path.at(0.01).subtract(pos);
        if (n.lengthSquared() > 1e-9) dir = n.normalize();
    }

    @Override
    public void tick() {
        if (dead) return;
        age++;
        final double eps = 0.004;
        double u2 = Math.min(1.0, u + eps);
        if (u2 - u < 1e-6) {
            land();
            return;
        }
        Vec3d a = path.at(u), b = path.at(u2);
        double perU = a.distanceTo(b) / (u2 - u);
        u = Math.min(1.0, u + speed / Math.max(perU, 1e-3));

        Vec3d np = path.at(u);
        Vec3d d = path.at(Math.min(1.0, u + eps)).subtract(np);
        if (d.lengthSquared() > 1e-9) dir = d.normalize();
        vel = dir.multiply(speed);
        pos = np;

        show(model, dir);
        Fx.trail(world, pos, dir, trail);
        if (sound != null && age % 7 == 0) Fx.sound(world, sound, pos, 3.0f, soundPitch);

        if (u >= 1.0 || (age > 6 && hitsTerrain())) land();
    }

    private void land() {
        Vec3d where = pos;
        kill();
        impact.hit(where);
    }
}
