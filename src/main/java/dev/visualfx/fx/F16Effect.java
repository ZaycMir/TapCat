package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** F-16 flies over the kill spot, drops a missile that dives onto it. */
public final class F16Effect extends KillEffect {
    private static final float SPEED = 150f;
    private static final float ALT = 46f;
    private static final float T_PASS = 2.1f;
    private static final float T_RELEASE = T_PASS - 95f / SPEED;
    private static final float MISSILE_TIME = 1.45f;
    private static final float SCALE = 0.95f;

    private final Vec3d dir;
    private Vec3d planePos;
    private Vec3d missilePos, missileDir = new Vec3d(0, -1, 0);
    private Vec3d p0, m0, p1, m1;
    private boolean released, whistled, hit;
    private float missileT, sinceHit;
    private Blast.Aftermath after;
    private final FollowSound jet;
    private FollowSound rocketSound;

    public F16Effect(Vec3d target, Vec3d viewer) {
        super(target, viewer);
        Vec3d to = new Vec3d(target.x - viewer.x, 0, target.z - viewer.z);
        Vec3d d;
        if (to.lengthSquared() < 0.5) {
            d = Fx.horiz(rng.nextDouble() * Math.PI * 2);
        } else {
            to = to.normalize();
            d = new Vec3d(-to.z, 0, to.x);
            if (rng.nextBoolean()) d = d.multiply(-1);
        }
        dir = d;
        planePos = planeAt(0f);
        jet = loop(new FollowSound(VfxSounds.JET_LOOP, () -> planePos, 6.0f, 1.0f));
    }

    private Vec3d planeAt(float time) {
        double along = SPEED * (time - T_PASS);
        return target.add(dir.multiply(along)).add(0, ALT + Math.sin(time * 1.3) * 0.6, 0);
    }

    @Override
    public boolean update(float dt, ClientWorld w, MinecraftClient mc) {
        t += dt;
        planePos = planeAt(t);

        // doppler: pitch follows radial speed towards the listener
        Vec3d cam = mc.gameRenderer.getCamera().getPos();
        Vec3d toL = cam.subtract(planePos);
        if (toL.lengthSquared() > 1e-3) {
            double vr = dir.multiply(SPEED).dotProduct(toL.normalize());
            float pitch = (float) (1.0 / (1.0 - vr / 330.0 * 1.25));
            jet.setLevel(6.0f, Math.max(0.55f, Math.min(1.6f, pitch)));
        }

        if (pTick && dist(mc, planePos) < 70) {
            Vec3d tail = planePos.subtract(dir.multiply(8.2 * SCALE));
            w.addParticle(ParticleTypes.CLOUD, tail.x, tail.y, tail.z, 0, 0, 0);
            if (rng.nextInt(2) == 0) w.addParticle(ParticleTypes.FLAME, tail.x, tail.y, tail.z, 0, 0, 0);
            if (released && t < T_RELEASE + 1.1f) {
                w.addParticle(ParticleTypes.END_ROD, tail.x + (rng.nextDouble() - 0.5), tail.y - 1.2, tail.z + (rng.nextDouble() - 0.5),
                        dir.x * 0.1, -0.12, dir.z * 0.1);
            }
        }

        if (!released && t >= T_RELEASE) release(w);

        if (released && !hit) {
            missileT += dt;
            float s = Fx.c01(missileT / MISSILE_TIME);
            missilePos = Fx.hermite(p0, m0, p1, m1, s);
            Vec3d ahead = Fx.hermite(p0, m0, p1, m1, Math.min(1f, s + 0.01f));
            Vec3d v = ahead.subtract(missilePos);
            if (v.lengthSquared() > 1e-9) missileDir = v.normalize();

            if (pTick && missileT > 0.3f && dist(mc, missilePos) < 70) {
                Vec3d tail = missilePos.subtract(missileDir.multiply(1.6));
                w.addParticle(ParticleTypes.CLOUD, tail.x, tail.y, tail.z, 0, 0, 0);
                w.addParticle(ParticleTypes.FLAME, tail.x, tail.y, tail.z, 0, 0, 0);
                w.addParticle(ParticleTypes.SMOKE, tail.x, tail.y, tail.z, 0, 0, 0);
            }
            if (s > 0.55f && !whistled) {
                whistled = true;
                VfxSounds.play(VfxSounds.DIVE_WHISTLE, missilePos.lerp(target, 0.5), 4.5f, 0.9f);
            }
            if (rocketSound != null) rocketSound.setLevel(3.6f, 0.9f + 0.4f * s);
            if (missileT >= MISSILE_TIME) {
                hit = true;
                if (rocketSound != null) rocketSound.stop();
                after = Blast.detonate(w, target.add(0, 0.3, 0), 3.0f);
            }
        }
        if (hit) {
            sinceHit += dt;
            if (after != null) after.update(dt, w);
        }
        boolean planeGone = t > T_PASS + 2.4f;
        return !(planeGone && hit && sinceHit > 6.5f && (after == null || after.done()));
    }

    private void release(ClientWorld w) {
        released = true;
        Vec3d pp = planeAt(T_RELEASE);
        Vec3d wingSide = new Vec3d(dir.z, 0, -dir.x);   // model +X in world
        p0 = pp.add(wingSide.multiply(-2.1 * SCALE)).add(0, -1.1, 0);
        m0 = dir.multiply(SPEED * 0.75).add(0, -9, 0).multiply(MISSILE_TIME);
        p1 = target.add(0, 0.4, 0);
        m1 = dir.multiply(18).add(0, -85, 0).multiply(MISSILE_TIME);
        missilePos = p0;
        VfxSounds.play(VfxSounds.FIREWORK_LAUNCH, pp, 2.5f, 0.8f);
        rocketSound = loop(new FollowSound(VfxSounds.ROCKET_LOOP, () -> missilePos == null ? planePos : missilePos, 3.6f, 0.9f));
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld w, float partial) {
        float flick = 0.85f + 0.15f * (float) Math.sin(t * 70) + rng.nextFloat() * 0.1f;
        Mesh m = new Mesh(ms, vcp, Fx.sky());

        ms.push();
        ms.translate(planePos.x - cam.x, planePos.y - cam.y, planePos.z - cam.z);
        float roll = 0.13f * (float) Math.sin(t * 1.7);
        ms.multiply(new Quaternionf().rotateY(Fx.yawOf(dir)).rotateX(-0.025f).rotateZ(roll));
        ms.scale(SCALE, SCALE, SCALE);
        Models.f16(m, true, released ? flick * 1.15f : flick, !released);
        ms.pop();

        if (released && !hit && missilePos != null) {
            m.light = Fx.light(w, missilePos.x, missilePos.y, missilePos.z);
            ms.push();
            ms.translate(missilePos.x - cam.x, missilePos.y - cam.y, missilePos.z - cam.z);
            ms.multiply(new Quaternionf().rotateY(Fx.yawOf(missileDir)).rotateX(-Fx.pitchOf(missileDir)));
            ms.scale(1.3f, 1.3f, 1.3f);
            Models.missile(m, missileT > 0.3f, flick);
            ms.pop();
        }
        m.finish();
    }
}
