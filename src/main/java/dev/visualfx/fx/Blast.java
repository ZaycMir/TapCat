package dev.visualfx.fx;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/** Shared explosion: instant burst (particles, sound, flash, shake) plus a rising smoke column. */
public final class Blast {
    private Blast() {}

    /**
     * @param power 1 = small (FPV), 2 = medium (drone / missile), 3 = big (F-16)
     * @return the lingering smoke column – call {@link Aftermath#update} every frame
     */
    public static Aftermath detonate(ClientWorld w, Vec3d p, float power) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Random rng = new Random();
        double dist = mc.gameRenderer.getCamera().getPos().distanceTo(p);
        float near = (float) MathHelper.clamp(1.0 - dist / (45.0 * power), 0.0, 1.0);

        KillEffectManager.flash(0.55f * near * Math.min(power, 2.2f));
        KillEffectManager.shake(1.5f * power * near);

        VfxSounds.play(VfxSounds.IMPACT, p, 4.0f * power, 0.95f - 0.07f * power);
        VfxSounds.play(VfxSounds.EXPLODE, p, 3.0f * power, 0.75f);
        if (power >= 2f) VfxSounds.play(VfxSounds.THUNDER, p, 5.0f, 0.65f);

        BlockState ground = w.getBlockState(BlockPos.ofFloored(p.x, p.y - 0.6, p.z));
        if (ground.isAir()) ground = Blocks.DIRT.getDefaultState();
        BlockStateParticleEffect dirt = new BlockStateParticleEffect(ParticleTypes.BLOCK, ground);

        w.addParticle(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 0.5, p.z, 0, 0, 0);
        w.addParticle(ParticleTypes.FLASH, p.x, p.y + 1.0, p.z, 0, 0, 0);
        int n = (int) (26 * power);
        for (int i = 0; i < n; i++) {
            double a = rng.nextDouble() * Math.PI * 2, up = rng.nextDouble() * 0.9 + 0.1, sp = (0.25 + rng.nextDouble() * 0.7) * (0.6 + 0.3 * power);
            w.addParticle(ParticleTypes.FLAME, p.x, p.y + 0.4, p.z, Math.cos(a) * sp, up * sp * 1.3, Math.sin(a) * sp);
            if (i % 2 == 0) w.addParticle(ParticleTypes.LAVA, p.x, p.y + 0.5, p.z, Math.cos(a) * sp * 0.7, up * sp * 1.6, Math.sin(a) * sp * 0.7);
            if (i % 3 == 0) w.addParticle(ParticleTypes.EXPLOSION, p.x + (rng.nextDouble() - 0.5) * 2 * power, p.y + rng.nextDouble() * 1.5, p.z + (rng.nextDouble() - 0.5) * 2 * power, 0, 0, 0);
        }
        int d = (int) (45 * power);
        for (int i = 0; i < d; i++) {
            double a = rng.nextDouble() * Math.PI * 2, sp = 0.2 + rng.nextDouble() * 0.9;
            w.addParticle(dirt, p.x, p.y + 0.2, p.z, Math.cos(a) * sp, 0.5 + rng.nextDouble() * 1.1, Math.sin(a) * sp);
        }
        int ring = (int) (40 + 12 * power);
        for (int i = 0; i < ring; i++) {
            double a = Math.PI * 2 * i / ring;
            double sp = 0.55 + 0.12 * power;
            w.addParticle(ParticleTypes.CLOUD, p.x, p.y + 0.15, p.z, Math.cos(a) * sp, 0.02, Math.sin(a) * sp);
        }
        return new Aftermath(p, power);
    }

    /** small pop used by cluster bomblets */
    public static void pop(ClientWorld w, Vec3d p) {
        Random rng = new Random();
        w.addParticle(ParticleTypes.EXPLOSION, p.x, p.y + 0.3, p.z, 0, 0, 0);
        for (int i = 0; i < 8; i++) {
            double a = rng.nextDouble() * Math.PI * 2, sp = 0.15 + rng.nextDouble() * 0.3;
            w.addParticle(ParticleTypes.FLAME, p.x, p.y + 0.3, p.z, Math.cos(a) * sp, 0.2 + rng.nextDouble() * 0.3, Math.sin(a) * sp);
            w.addParticle(ParticleTypes.SMOKE, p.x, p.y + 0.3, p.z, Math.cos(a) * sp * 0.4, 0.15, Math.sin(a) * sp * 0.4);
        }
        VfxSounds.play(VfxSounds.EXPLODE, p, 1.4f, 1.25f + rng.nextFloat() * 0.3f);
    }

    public static final class Aftermath {
        private final Vec3d p;
        private final float power;
        private final Random rng = new Random();
        private float acc;
        private int step;
        private static final int STEPS = 90;   // 20 Hz

        Aftermath(Vec3d p, float power) {
            this.p = p;
            this.power = power;
        }

        public boolean done() { return step >= STEPS; }

        public void update(float dt, ClientWorld w) {
            if (done()) return;
            acc += dt;
            while (acc >= 0.05f && step < STEPS) {
                acc -= 0.05f;
                tick(w, step++);
            }
        }

        private void tick(ClientWorld w, int i) {
            float s = power;
            double maxH = 7.0 * s;
            double h = Math.min(i * 0.32 * s, maxH);

            if (i < 60) {
                for (int k = 0; k < 3; k++) {
                    double a = rng.nextDouble() * Math.PI * 2, r = rng.nextDouble() * 0.9 * s;
                    double yy = p.y + rng.nextDouble() * h;
                    w.addParticle(ParticleTypes.LARGE_SMOKE, p.x + Math.cos(a) * r, yy, p.z + Math.sin(a) * r, 0, 0.04 + rng.nextDouble() * 0.04, 0);
                }
            }
            if (i < 26) {
                for (int k = 0; k < 2; k++) {
                    double a = rng.nextDouble() * Math.PI * 2, r = rng.nextDouble() * 1.4 * s;
                    w.addParticle(ParticleTypes.FLAME, p.x + Math.cos(a) * r, p.y + 0.2, p.z + Math.sin(a) * r, 0, 0.05, 0);
                    if (k == 0) w.addParticle(ParticleTypes.LAVA, p.x + Math.cos(a) * r * 0.5, p.y + 0.5, p.z + Math.sin(a) * r * 0.5, 0, 0, 0);
                }
            }
            // mushroom cap
            if (i >= 14 && i < 70) {
                double capY = p.y + maxH;
                for (int k = 0; k < 5; k++) {
                    double a = rng.nextDouble() * Math.PI * 2;
                    double rr = (1.2 + rng.nextDouble() * 1.6) * s;
                    double sp = 0.035 + rng.nextDouble() * 0.04;
                    w.addParticle(ParticleTypes.LARGE_SMOKE, p.x + Math.cos(a) * rr * 0.3, capY + (rng.nextDouble() - 0.3) * s,
                            p.z + Math.sin(a) * rr * 0.3, Math.cos(a) * sp, 0.012, Math.sin(a) * sp);
                }
            }
            if (i % 3 == 0 && i < 70) {
                double a = rng.nextDouble() * Math.PI * 2, r = rng.nextDouble() * 2.5 * s;
                w.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x + Math.cos(a) * r, p.y + 0.3, p.z + Math.sin(a) * r, 0, 0.06, 0);
            }
        }
    }
}
