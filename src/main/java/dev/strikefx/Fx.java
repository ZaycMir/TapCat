package dev.strikefx;

import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/** Particles, sounds and small math helpers. */
public final class Fx {
    private Fx() {}

    public enum Trail { CRUISE, BALLISTIC, ROCKET, FPV, SHAHED, INTERCEPTOR, PLANE, SHELL }

    private static final Map<String, SoundEvent> SOUNDS = new HashMap<>();

    /** particle that long-distance players can see too */
    public static <T extends ParticleEffect> void particles(ServerWorld w, T eff, double x, double y, double z,
                                                            int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p.squaredDistanceTo(x, y, z) < 200.0 * 200.0) {
                p.networkHandler.sendPacket(new ParticleS2CPacket(eff, true, false, x, y, z, (float) dx, (float) dy, (float) dz, (float) speed, count));
            }
        }
    }

    public static void sound(ServerWorld w, String vanillaId, Vec3d p, float volume, float pitch) {
        SoundEvent ev = SOUNDS.computeIfAbsent(vanillaId, id -> SoundEvent.of(Identifier.ofVanilla(id)));
        w.playSound(null, p.x, p.y, p.z, ev, SoundCategory.AMBIENT, volume, pitch);
    }

    public static void trail(ServerWorld w, Vec3d pos, Vec3d dir, Trail kind) {
        Vec3d back = dir.multiply(-1);
        switch (kind) {
            case CRUISE -> {
                Vec3d t = pos.add(back.multiply(1.6));
                particles(w, ParticleTypes.FLAME, t.x, t.y, t.z, 2, .05, .05, .05, .01);
                particles(w, ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y, t.z, 1, 0, 0, 0, 0.002);
                particles(w, ParticleTypes.SMOKE, t.x, t.y, t.z, 2, .1, .1, .1, .01);
            }
            case BALLISTIC -> {
                Vec3d t = pos.add(back.multiply(2.6));
                particles(w, ParticleTypes.FLAME, t.x, t.y, t.z, 4, .12, .12, .12, .02);
                particles(w, ParticleTypes.LARGE_SMOKE, t.x, t.y, t.z, 2, .15, .15, .15, .01);
                particles(w, ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y, t.z, 1, 0, 0, 0, 0.002);
            }
            case ROCKET -> {
                Vec3d t = pos.add(back.multiply(2.0));
                particles(w, ParticleTypes.FLAME, t.x, t.y, t.z, 3, .08, .08, .08, .015);
                particles(w, ParticleTypes.CLOUD, t.x, t.y, t.z, 1, .05, .05, .05, .005);
                particles(w, ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y, t.z, 1, 0, 0, 0, 0.002);
            }
            case FPV -> {
                particles(w, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 1, .1, .1, .1, .02);
                particles(w, ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 1, .05, .05, .05, .002);
            }
            case SHAHED -> {
                Vec3d t = pos.add(back.multiply(1.9));
                particles(w, ParticleTypes.SMOKE, t.x, t.y, t.z, 2, .06, .06, .06, .004);
                particles(w, ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y, t.z, 1, 0, 0, 0, 0.002);
            }
            case INTERCEPTOR -> {
                Vec3d t = pos.add(back.multiply(1.2));
                particles(w, ParticleTypes.FLAME, t.x, t.y, t.z, 2, .04, .04, .04, .01);
                particles(w, ParticleTypes.CLOUD, t.x, t.y, t.z, 2, .05, .05, .05, .004);
            }
            case SHELL -> {
                particles(w, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 1, .05, .05, .05, .01);
                particles(w, ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 1, .03, .03, .03, .002);
            }
            case PLANE -> {
                Vec3d t = pos.add(back.multiply(4.2));
                particles(w, ParticleTypes.FLAME, t.x, t.y, t.z, 3, .08, .08, .08, .02);
                particles(w, ParticleTypes.CLOUD, t.x, t.y, t.z, 2, .12, .12, .12, .004);
            }
        }
    }

    /** action-bar message for players near a point */
    public static void notify(ServerWorld w, Vec3d p, String msg) {
        for (ServerPlayerEntity pl : w.getPlayers()) {
            if (pl.squaredDistanceTo(p.x, p.y, p.z) < 200.0 * 200.0) pl.sendMessage(Text.literal(msg), true);
        }
    }

    public static Vec3d bezier(Vec3d a, Vec3d c, Vec3d b, double u) {
        double k = 1 - u;
        return a.multiply(k * k).add(c.multiply(2 * k * u)).add(b.multiply(u * u));
    }

    public static Vec3d horiz(double angle) {
        return new Vec3d(Math.cos(angle), 0, Math.sin(angle));
    }
}
