package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** HIMARS salvo: air-raid siren, rockets arc in from far away, the middle one air-bursts into bomblets. */
public final class HimarsEffect extends KillEffect {
    private static final float FLIGHT = 2.6f;
    private static final float[] DELAY = {0.0f, 0.55f, 1.1f};
    private static final double[][] OFFSET = {{3.6, -2.4}, {-3.2, 3.0}, {0.0, 0.0}};
    private static final float[] POWER = {1.8f, 0f, 2.7f};   // 0 = air burst
    private static final float SCALE = 1.5f;

    private static final class Rocket {
        Vec3d p0, m0, p1, m1, pos, dir = new Vec3d(0, -1, 0);
        boolean done, whistled, burst;
        float time;
        FollowSound sound;
    }

    private static final class Bomblet {
        Vec3d p, v;
        float delay;
        boolean popped;
    }

    private final Rocket[] rockets = new Rocket[3];
    private final List<Bomblet> bomblets = new ArrayList<>();
    private final List<Blast.Aftermath> afters = new ArrayList<>();
    private final FollowSound alarm;
    private boolean rumbled;
    private int landed;
    private float sinceLast;

    public HimarsEffect(Vec3d target, Vec3d viewer) {
        super(target, viewer);
        MinecraftClient mc = MinecraftClient.getInstance();
        double base = rng.nextDouble() * Math.PI * 2;
        if (mc.player != null) {
            Vec3d look = mc.player.getRotationVec(1f);
            base = Math.atan2(look.z, look.x) + (rng.nextDouble() - 0.5) * 1.0;
        }
        for (int i = 0; i < 3; i++) {
            Rocket r = new Rocket();
            Vec3d h = Fx.horiz(base + (i - 1) * 0.16);
            Vec3d hit = target.add(OFFSET[i][0], 0.4, OFFSET[i][1]);
            r.p0 = hit.add(h.multiply(125)).add(0, 100 + i * 4, 0);
            r.m0 = h.multiply(-54).add(0, 8, 0).multiply(FLIGHT);
            r.p1 = hit;
            r.m1 = h.multiply(-16).add(0, -105, 0).multiply(FLIGHT);
            r.pos = r.p0;
            rockets[i] = r;
        }
        alarm = loop(new FollowSound(VfxSounds.SIREN, () -> MinecraftClient.getInstance().gameRenderer.getCamera().getPos(), 1.3f, 0.85f));
    }

    @Override
    public boolean update(float dt, ClientWorld w, MinecraftClient mc) {
        t += dt;
        if (t > 3.4f) alarm.stop();
        if (!rumbled && t > 0.7f) {
            rumbled = true;
            VfxSounds.playAtListener(VfxSounds.RUMBLE, 2.6f, 0.9f);
        }

        for (int i = 0; i < 3; i++) {
            Rocket r = rockets[i];
            if (r.done || t < DELAY[i]) continue;
            if (r.sound == null) {
                final Rocket rr = r;
                r.sound = loop(new FollowSound(VfxSounds.ROCKET_LOOP, () -> rr.pos, 4.2f, 0.85f));
            }
            r.time += dt;
            float s = Fx.c01(r.time / FLIGHT);
            r.pos = Fx.hermite(r.p0, r.m0, r.p1, r.m1, s);
            Vec3d d = Fx.hermite(r.p0, r.m0, r.p1, r.m1, Math.min(1f, s + 0.01f)).subtract(r.pos);
            if (d.lengthSquared() > 1e-9) r.dir = d.normalize();
            r.sound.setLevel(4.2f, 0.85f + 0.5f * s);

            if (pTick && dist(mc, r.pos) < 75) {
                Vec3d tail = r.pos.subtract(r.dir.multiply(3.2));
                w.addParticle(ParticleTypes.CLOUD, tail.x, tail.y, tail.z, 0, 0, 0);
                w.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, tail.x, tail.y, tail.z, 0, 0.01, 0);
                w.addParticle(ParticleTypes.FLAME, tail.x, tail.y, tail.z, 0, 0, 0);
            }
            if (s > 0.5f && !r.whistled) {
                r.whistled = true;
                VfxSounds.play(VfxSounds.DIVE_WHISTLE, r.pos.lerp(target, 0.5), 4.5f, 0.85f + 0.1f * i);
            }
            if (POWER[i] == 0f && !r.burst && s > 0.9f) {
                airBurst(w, r);
                continue;
            }
            if (r.time >= FLIGHT) {
                r.done = true;
                r.sound.stop();
                landed++;
                if (POWER[i] > 0f) afters.add(Blast.detonate(w, r.p1, POWER[i]));
            }
        }

        for (Bomblet b : bomblets) {
            if (b.popped) continue;
            if (b.delay > 0) { b.delay -= dt; continue; }
            b.v = b.v.add(0, -20 * dt, 0);
            b.p = b.p.add(b.v.multiply(dt));
            if (pTick) w.addParticle(ParticleTypes.SMOKE, b.p.x, b.p.y, b.p.z, 0, 0, 0);
            if (b.p.y <= target.y + 0.1) {
                b.popped = true;
                Blast.pop(w, new Vec3d(b.p.x, target.y + 0.1, b.p.z));
            }
        }
        for (Blast.Aftermath a : afters) a.update(dt, w);

        boolean allDone = landed >= 3;
        if (allDone) sinceLast += dt;
        boolean bombsDone = true;
        for (Bomblet b : bomblets) if (!b.popped) { bombsDone = false; break; }
        boolean aftersDone = true;
        for (Blast.Aftermath a : afters) if (!a.done()) { aftersDone = false; break; }
        return !(allDone && bombsDone && aftersDone && sinceLast > 1.0f);
    }

    private void airBurst(ClientWorld w, Rocket r) {
        r.burst = true;
        Vec3d p = r.pos;
        w.addParticle(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 0, 0, 0);
        w.addParticle(ParticleTypes.FLASH, p.x, p.y, p.z, 0, 0, 0);
        VfxSounds.play(VfxSounds.EXPLODE, p, 3.0f, 1.0f);
        KillEffectManager.flash(0.25f);
        for (int i = 0; i < 16; i++) {
            Bomblet b = new Bomblet();
            double a = rng.nextDouble() * Math.PI * 2, sp = 2 + rng.nextDouble() * 5;
            b.p = p;
            b.v = new Vec3d(Math.cos(a) * sp, -2 - rng.nextDouble() * 4, Math.sin(a) * sp);
            b.delay = rng.nextFloat() * 0.25f;
            bomblets.add(b);
        }
        r.done = true;   // the rocket body is gone after the burst
        r.sound.stop();
        landed++;
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld w, float partial) {
        Mesh m = new Mesh(ms, vcp, Fx.sky());
        float flick = 0.85f + 0.15f * (float) Math.sin(t * 60) + rng.nextFloat() * 0.1f;
        for (int i = 0; i < 3; i++) {
            Rocket r = rockets[i];
            if (r.done || t < DELAY[i]) continue;
            m.light = Fx.light(w, r.pos.x, r.pos.y, r.pos.z);
            ms.push();
            ms.translate(r.pos.x - cam.x, r.pos.y - cam.y, r.pos.z - cam.z);
            ms.multiply(new Quaternionf().rotateY(Fx.yawOf(r.dir)).rotateX(-Fx.pitchOf(r.dir)));
            ms.scale(SCALE, SCALE, SCALE);
            Models.rocket(m, true, flick);
            ms.pop();
        }
        m.light = Fx.light(w, target.x, target.y + 5, target.z);
        for (Bomblet b : bomblets) {
            if (b.popped || b.delay > 0) continue;
            ms.push();
            ms.translate(b.p.x - cam.x, b.p.y - cam.y, b.p.z - cam.z);
            m.cbox(0f, 0f, 0f, 0.09f, 0.09f, 0.09f, 0x2b2d2a);
            ms.pop();
        }
        m.finish();
    }
}
