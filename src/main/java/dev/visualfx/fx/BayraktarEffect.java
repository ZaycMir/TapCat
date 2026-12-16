package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** Bayraktar TB2 spirals in, circles the spot, lases it and drops a glide bomb. */
public final class BayraktarEffect extends KillEffect {
    private static final float R_FAR = 125f, R_ORBIT = 38f, ALT = 32f;
    private static final float OMEGA = 0.72f;
    private static final float T_SETTLE = 2.6f, T_FIRE = 4.9f, T_LEAVE = 7.9f;
    private static final float BOMB_TIME = 1.8f;
    private static final float SCALE = 0.85f;

    private final float theta0;
    private Vec3d pos, dir = new Vec3d(1, 0, 0);
    private float prop, bank;
    private boolean released, whistled, hit;
    private Vec3d bombPos, bombDir = new Vec3d(0, -1, 0), p0, m0, p1, m1;
    private float bombT, sinceHit;
    private Blast.Aftermath after;
    private final FollowSound buzz;
    private FollowSound laserHum;

    public BayraktarEffect(Vec3d target, Vec3d viewer) {
        super(target, viewer);
        MinecraftClient mc = MinecraftClient.getInstance();
        double base = rng.nextDouble() * Math.PI * 2;
        if (mc.player != null) {
            Vec3d look = mc.player.getRotationVec(1f);
            base = Math.atan2(look.z, look.x) + (rng.nextDouble() - 0.5) * 0.8;
        }
        theta0 = (float) base - 1.1f;   // so the drone swings into view
        pos = at(0f);
        buzz = loop(new FollowSound(VfxSounds.DRONE_LOOP, () -> pos, 3.4f, 0.72f));
    }

    private float radius(float time) {
        if (time < T_SETTLE) return Fx.lerp(R_FAR, R_ORBIT, Fx.smooth(time / T_SETTLE));
        if (time < T_LEAVE) return R_ORBIT;
        return Fx.lerp(R_ORBIT, 170f, Fx.smooth((time - T_LEAVE) / 3.2f));
    }

    private Vec3d at(float time) {
        float th = theta0 + OMEGA * time;
        float r = radius(time);
        return target.add(Math.cos(th) * r, ALT + Math.sin(time * 0.9) * 1.8, Math.sin(th) * r);
    }

    private boolean laserOn() { return t > T_FIRE - 1.2f && !hit; }

    @Override
    public boolean update(float dt, ClientWorld w, MinecraftClient mc) {
        t += dt;
        pos = at(t);
        Vec3d v = at(t + 0.05f).subtract(pos);
        if (v.lengthSquared() > 1e-9) dir = v.normalize();
        float wantBank = t < T_SETTLE ? 0.18f : 0.34f;
        bank = Fx.lerp(bank, wantBank, Math.min(1f, dt * 2f));
        prop += dt * 2600f;

        if (!released && t >= T_FIRE) release(w);
        if (released && !hit) {
            bombT += dt;
            float s = Fx.c01(bombT / BOMB_TIME);
            bombPos = Fx.hermite(p0, m0, p1, m1, s);
            Vec3d ahead = Fx.hermite(p0, m0, p1, m1, Math.min(1f, s + 0.01f));
            Vec3d d = ahead.subtract(bombPos);
            if (d.lengthSquared() > 1e-9) bombDir = d.normalize();
            if (pTick && dist(mc, bombPos) < 60 && rng.nextInt(2) == 0) {
                w.addParticle(ParticleTypes.CLOUD, bombPos.x, bombPos.y, bombPos.z, 0, 0, 0);
            }
            if (s > 0.45f && !whistled) {
                whistled = true;
                VfxSounds.play(VfxSounds.DIVE_WHISTLE, bombPos.lerp(target, 0.4), 4.5f, 1.05f);
            }
            if (bombT >= BOMB_TIME) {
                hit = true;
                after = Blast.detonate(w, target.add(0, 0.3, 0), 2.1f);
            }
        }
        if (hit) {
            sinceHit += dt;
            if (after != null) after.update(dt, w);
        }
        return !(t > T_LEAVE + 3.4f && hit && sinceHit > 6f && (after == null || after.done()));
    }

    private void release(ClientWorld w) {
        released = true;
        Vec3d vel = dir.multiply(OMEGA * R_ORBIT);
        Vec3d toT = new Vec3d(target.x - pos.x, 0, target.z - pos.z).normalize();
        p0 = pos.add(0, -0.8, 0);
        m0 = vel.multiply(0.55).add(toT.multiply(20)).add(0, -5, 0).multiply(BOMB_TIME);
        p1 = target.add(0, 0.4, 0);
        m1 = toT.multiply(6).add(0, -60, 0).multiply(BOMB_TIME);
        bombPos = p0;
        VfxSounds.play(VfxSounds.THUMP, pos, 2.0f, 1.1f);
        VfxSounds.play(VfxSounds.DIVE_WHISTLE, pos, 3.0f, 1.3f);
        for (int i = 0; i < 6; i++) {
            w.addParticle(ParticleTypes.POOF, pos.x, pos.y - 0.4, pos.z, (rng.nextDouble() - 0.5) * 0.1, -0.02, (rng.nextDouble() - 0.5) * 0.1);
        }
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld w, float partial) {
        Mesh m = new Mesh(ms, vcp, Fx.sky());

        ms.push();
        ms.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        ms.multiply(new Quaternionf().rotateY(Fx.yawOf(dir)).rotateZ(bank));
        ms.scale(SCALE, SCALE, SCALE);
        Models.tb2(m, prop, true, !released);
        ms.pop();

        if (released && !hit && bombPos != null) {
            m.light = Fx.light(w, bombPos.x, bombPos.y, bombPos.z);
            ms.push();
            ms.translate(bombPos.x - cam.x, bombPos.y - cam.y, bombPos.z - cam.z);
            ms.multiply(new Quaternionf().rotateY(Fx.yawOf(bombDir)).rotateX(-Fx.pitchOf(bombDir)));
            ms.scale(1.6f, 1.6f, 1.6f);
            Models.bomb(m);
            ms.pop();
        }

        if (laserOn()) {
            m.glass = true;
            m.alpha = 120;
            int old = m.pushEmissive();
            float pulse = 0.75f + 0.25f * (float) Math.sin(t * 30);
            m.alpha = (int) (130 * pulse);
            m.beam((float) (pos.x - cam.x), (float) (pos.y - 0.5 - cam.y), (float) (pos.z - cam.z),
                    (float) (target.x - cam.x), (float) (target.y + 0.05 - cam.y), (float) (target.z - cam.z), 0.05f, 0xff2020);
            m.push();
            m.move((float) (target.x - cam.x), (float) (target.y + 0.06 - cam.y), (float) (target.z - cam.z));
            m.rotY(t * 90f);
            m.alpha = 170;
            m.ring(1.0f, 1.18f, 28, 0f, 0xff2a2a);
            m.ring(0.15f, 0.3f, 12, 0f, 0xff2a2a);
            for (int i = 0; i < 4; i++) {
                m.push();
                m.rotY(i * 90f);
                m.box(0.5f, 0f, -0.04f, 1.5f, 0.02f, 0.04f, 0xff2a2a);
                m.pop();
            }
            m.pop();
            m.popEmissive(old);
            m.glass = false;
            m.alpha = 255;
        }
        m.finish();
    }
}
