package dev.strikefx;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/** Launches the different strike types at a target position. */
public final class Strikes {
    private Strikes() {}

    private static final Random RNG = new Random();

    /** @return short description (with flight time) for the chat */
    public static String launch(ServerWorld w, StrikeType type, Vec3d target) {
        Vec3d h = Fx.horiz(RNG.nextDouble() * Math.PI * 2);
        switch (type) {
            case CRUISE -> {
                Vec3d s = target.add(h.multiply(100)).add(0, 38, 0);
                Vec3d c = target.add(h.multiply(36)).add(0, 36, 0);
                Shots.add(new PathShot(w, u -> Fx.bezier(s, c, target, u), Models.CRUISE, 2.3, Fx.Trail.CRUISE,
                        "entity.firework_rocket.launch", 0.8f, 0.7,
                        p -> Destruction.strike(w, p, 6.5, 5f)));
                Fx.sound(w, "entity.firework_rocket.launch", s, 6f, 0.7f);
                return type.title + ": подлёт ~3 сек";
            }
            case BALLISTIC -> {
                Vec3d s = target.add(h.multiply(110));
                Shots.add(new BallisticShot(w, s, target, 130, 0.04, Models.BALLISTIC, Fx.Trail.BALLISTIC,
                        "entity.firework_rocket.launch", 0.4,
                        p -> Destruction.strike(w, p, 11, 9f)));
                launchSmoke(w, s);
                return type.title + ": подлёт ~6.5 сек, дуга до ~80 блоков";
            }
            case HIMARS -> {
                double[][] off = {{3.5, -2.5}, {-3.0, 3.2}, {0, 0}};
                for (int i = 0; i < 3; i++) {
                    final int k = i;
                    Tasks.later(i * 12 + 1, () -> {
                        double ang = (k - 1) * 0.12;
                        Vec3d dir = new Vec3d(h.x * Math.cos(ang) - h.z * Math.sin(ang), 0, h.x * Math.sin(ang) + h.z * Math.cos(ang));
                        Vec3d s = target.add(dir.multiply(95));
                        Vec3d tgt = target.add(off[k][0], 0, off[k][1]);
                        boolean last = k == 2;
                        Shots.add(new BallisticShot(w, s, tgt, 70, 0.05, Models.ROCKET, Fx.Trail.ROCKET,
                                "entity.firework_rocket.launch", 0.3,
                                p -> Destruction.strike(w, p, last ? 6.5 : 5, last ? 5f : 4f)));
                        launchSmoke(w, s);
                    });
                }
                return type.title + ": 3 ракеты, подлёт ~3.5 сек";
            }
            case FPV -> {
                Vec3d aim = target.add(0, 0.9, 0);
                Vec3d s = aim.add(h.multiply(70)).add(0, 16, 0);
                Vec3d side = new Vec3d(-h.z, 0, h.x);
                Shots.add(new PathShot(w, u -> {
                    double ease = Math.pow(u, 1.12);
                    Vec3d base = s.lerp(aim, ease);
                    double fade = Math.pow(1 - u, 1.2);
                    double sway = Math.sin(u * Math.PI * 2 * 1.6 + 0.6) * 5.5 * fade;
                    double bob = Math.sin(u * Math.PI * 2 * 2.4) * 1.4 * fade;
                    double dive = Math.sin(Math.min(1.0, u * 1.2) * Math.PI * 0.5);
                    double y = s.y + (aim.y - s.y) * (dive * dive * 0.35 + ease * 0.65) + bob;
                    return new Vec3d(base.x + side.x * sway, y, base.z + side.z * sway);
                }, Models.FPV, 1.5, Fx.Trail.FPV, "entity.bee.loop_aggressive", 1.8f, 0.55,
                        p -> Destruction.strike(w, p, 3.5, 3f)));
                return type.title + ": подлёт ~2.5 сек";
            }
            case SHAHED -> {
                Vec3d s = target.add(h.multiply(88)).add(0, 58, 0);
                Vec3d c = target.add(h.multiply(30)).add(0, 62, 0);
                Shots.add(new PathShot(w, u -> Fx.bezier(s, c, target, u), Models.SHAHED, 2.0, Fx.Trail.SHAHED,
                        "entity.bee.loop", 0.6f, 0.75,
                        p -> Destruction.strike(w, p, 5.5, 4f)));
                return type.title + ": подлёт ~3 сек";
            }
            case F16 -> {
                Shots.add(new PlaneShot(w, target, h, p -> Destruction.strike(w, p, 9, 7f)));
                return type.title + ": пролёт ~2 сек, бомба падает за ~1.7 сек до цели";
            }
        }
        return "?";
    }

    private static void launchSmoke(ServerWorld w, Vec3d s) {
        Fx.particles(w, ParticleTypes.CLOUD, s.x, s.y, s.z, 50, 1.5, 0.5, 1.5, 0.08);
        Fx.particles(w, ParticleTypes.LARGE_SMOKE, s.x, s.y, s.z, 20, 1.0, 0.5, 1.0, 0.05);
        Fx.sound(w, "entity.generic.explode", s, 5f, 1.4f);
    }
}
