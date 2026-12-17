package dev.strikefx;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Explosion with a crater that is carved shell by shell (a shock wave sweeps outwards),
 * part of the removed blocks become real flying falling-block entities that land again (rubble).
 */
public final class Destruction {
    private Destruction() {}

    private static final int PER_TICK = 900;
    private static final int MAX_DEBRIS = 150;
    private static final List<Job> JOBS = new ArrayList<>();

    public static void strike(ServerWorld w, Vec3d p, double radius, float power) {
        double r = Math.min(24.0, radius * StrikeConfig.scale());

        w.createExplosion(null, p.x, p.y + 0.2, p.z, power, World.ExplosionSourceType.NONE);
        Fx.sound(w, "entity.lightning_bolt.thunder", p, 9.0f, 0.55f);
        Fx.sound(w, "entity.generic.explode", p, 8.0f, 0.6f);
        Fx.particles(w, ParticleTypes.FLASH, p.x, p.y + 1, p.z, 1, 0, 0, 0, 0);
        Fx.particles(w, ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0);
        int ring = (int) (40 + 6 * r);
        for (int i = 0; i < ring; i++) {
            double a = Math.PI * 2 * i / ring;
            Fx.particles(w, ParticleTypes.CLOUD, p.x, p.y + 0.2, p.z, 0, Math.cos(a), 0.02, Math.sin(a), 0.6 + 0.04 * r);
        }
        Fx.particles(w, ParticleTypes.FLAME, p.x, p.y + 0.5, p.z, (int) (30 + 5 * r), r * 0.25, r * 0.15, r * 0.25, 0.12);
        Fx.particles(w, ParticleTypes.LAVA, p.x, p.y + 0.5, p.z, (int) (20 + 3 * r), r * 0.2, 0.2, r * 0.2, 0.0);

        if (StrikeConfig.breakBlocks()) JOBS.add(new Job(w, BlockPos.ofFloored(p), r, power));
        Tasks.add(new Aftermath(w, p, (float) (0.6 + r / 6.0)));
    }

    public static void tick() {
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job j = it.next();
            try {
                if (j.tick()) it.remove();
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.error("Crater job failed", t);
                it.remove();
            }
        }
    }

    public static void clear() { JOBS.clear(); }

    // ------------------------------------------------------------------ crater

    private static final class Entry {
        final BlockPos pos;
        final double d;      // 0 centre .. 1 rim

        Entry(BlockPos pos, double d) {
            this.pos = pos;
            this.d = d;
        }
    }

    private static final class Job {
        final ServerWorld w;
        final BlockPos centre;
        final float power;
        final List<Entry> list = new ArrayList<>();
        final Random rng = new Random();
        int idx, debris;

        Job(ServerWorld w, BlockPos c, double r, float power) {
            this.w = w;
            this.centre = c;
            this.power = power;
            int R = (int) Math.ceil(r);
            for (int dx = -R; dx <= R; dx++) {
                for (int dy = -R; dy <= R; dy++) {
                    for (int dz = -R; dz <= R; dz++) {
                        double d2 = dx * dx + dy * dy * 1.25 + dz * dz;
                        if (d2 <= r * r) list.add(new Entry(c.add(dx, dy, dz), Math.sqrt(d2) / r));
                    }
                }
            }
            list.sort(Comparator.comparingDouble(e -> e.d));
        }

        boolean tick() {
            int n = 0;
            while (idx < list.size() && n < PER_TICK) {
                process(list.get(idx++));
                n++;
            }
            return idx >= list.size();
        }

        void process(Entry e) {
            BlockPos pos = e.pos;
            if (!w.isChunkLoaded(pos)) return;
            BlockState st = w.getBlockState(pos);
            if (st.isAir() || !st.getFluidState().isEmpty()) return;
            if (st.getHardness(w, pos) < 0) return;

            float res = st.getBlock().getBlastResistance();
            double budget = power * 4.0 * (1.15 - e.d) * (0.8 + rng.nextDouble() * 0.4);
            if (res > budget) {
                if (e.d > 0.75 && rng.nextInt(3) == 0 && (st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.DIRT))) {
                    w.setBlockState(pos, Blocks.COARSE_DIRT.getDefaultState(), 2);
                }
                return;
            }

            double fx = pos.getX() + 0.5, fy = pos.getY() + 0.5, fz = pos.getZ() + 0.5;
            if (debris < MAX_DEBRIS && !st.hasBlockEntity() && rng.nextFloat() < 0.14f) {
                debris++;
                FallingBlockEntity fb = FallingBlockEntity.spawnFromBlock(w, pos, st);
                Vec3d out = new Vec3d(fx - centre.getX() - 0.5, fy - centre.getY() - 0.5, fz - centre.getZ() - 0.5);
                out = out.lengthSquared() < 1e-4 ? new Vec3d(0, 1, 0) : out.normalize();
                double sp = (0.25 + rng.nextDouble() * 0.6) * (1.3 - e.d) * (0.6 + 0.1 * power);
                fb.setVelocity(out.x * sp, out.y * sp + 0.35 + rng.nextDouble() * 0.55, out.z * sp);
                fb.velocityModified = true;
                fb.dropItem = false;
                fb.setHurtEntities(1.5f, 40);
            } else {
                w.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
                if (rng.nextInt(16) == 0) {
                    Fx.particles(w, new BlockStateParticleEffect(ParticleTypes.BLOCK, st), fx, fy, fz, 4, .3, .3, .3, 0.15);
                }
            }
        }
    }

    // ------------------------------------------------------------------ smoke column

    private static final class Aftermath implements Tasks.Task {
        final ServerWorld w;
        final Vec3d p;
        final float s;
        final Random rng = new Random();
        int age;

        Aftermath(ServerWorld w, Vec3d p, float s) {
            this.w = w;
            this.p = p;
            this.s = s;
        }

        @Override
        public boolean tick() {
            age++;
            if (age > 90) return false;
            double maxH = 7.0 * s;
            double h = Math.min(age * 0.32 * s, maxH);
            if (age < 60) {
                for (int k = 0; k < 2; k++) {
                    double a = rng.nextDouble() * Math.PI * 2, rr = rng.nextDouble() * 0.9 * s;
                    Fx.particles(w, ParticleTypes.LARGE_SMOKE, p.x + Math.cos(a) * rr, p.y + rng.nextDouble() * h,
                            p.z + Math.sin(a) * rr, 1, 0.2, 0.2, 0.2, 0.01);
                }
            }
            if (age < 26) {
                double a = rng.nextDouble() * Math.PI * 2, rr = rng.nextDouble() * 1.4 * s;
                Fx.particles(w, ParticleTypes.FLAME, p.x + Math.cos(a) * rr, p.y + 0.3, p.z + Math.sin(a) * rr, 2, .2, .1, .2, .02);
            }
            if (age >= 14 && age < 70) {
                double capY = p.y + maxH;
                Fx.particles(w, ParticleTypes.LARGE_SMOKE, p.x, capY, p.z, 5, 1.2 * s, 0.4 * s, 1.2 * s, 0.03);
            }
            if (age % 3 == 0 && age < 70) {
                double a = rng.nextDouble() * Math.PI * 2, rr = rng.nextDouble() * 2.5 * s;
                Fx.particles(w, ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x + Math.cos(a) * rr, p.y + 0.3, p.z + Math.sin(a) * rr, 0, 0, 0.06, 0, 1.0);
            }
            return true;
        }
    }
}
