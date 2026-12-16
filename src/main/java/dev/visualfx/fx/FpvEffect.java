package dev.visualfx.fx;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** Kamikaze FPV quadcopter: fast weaving approach, nose-down dive, small sharp explosion. */
public final class FpvEffect extends KillEffect {
    private static final float DURATION = 2.7f;
    private static final float SCALE = 1.7f;

    private final Vec3d start, aim, side;
    private Vec3d pos, dir = new Vec3d(0, 0, 1), prevPos;
    private float lateral, prop, bank;
    private boolean hit;
    private float sinceHit;
    private Blast.Aftermath after;
    private final FollowSound buzz;

    public FpvEffect(Vec3d target, Vec3d viewer) {
        super(target, viewer);
        MinecraftClient mc = MinecraftClient.getInstance();
        double base = rng.nextDouble() * Math.PI * 2;
        if (mc.player != null) {
            Vec3d look = mc.player.getRotationVec(1f);
            base = Math.atan2(look.z, look.x) + (rng.nextDouble() - 0.5) * 1.6;
        }
        Vec3d h = Fx.horiz(base);
        aim = target.add(0, 0.9, 0);
        start = aim.add(h.multiply(72)).add(0, 16, 0);
        side = new Vec3d(-h.z, 0, h.x);
        pos = start;
        prevPos = start;
        buzz = loop(new FollowSound(VfxSounds.DRONE_LOOP, () -> pos, 2.6f, 1.55f));
    }

    private Vec3d path(float u) {
        double ease = Math.pow(u, 1.12);
        Vec3d p = start.lerp(aim, ease);
        double fade = Math.pow(1 - u, 1.2);
        double sway = Math.sin(u * Math.PI * 2 * 1.6 + 0.6) * 5.5 * fade;
        double bob = Math.sin(u * Math.PI * 2 * 2.4) * 1.4 * fade;
        // low "skim" over the ground before the final dive
        double dive = Math.sin(Math.min(1.0, u * 1.2) * Math.PI * 0.5);
        return new Vec3d(p.x + side.x * sway, Fx.lerp(start.y, aim.y, dive * dive * 0.35 + ease * 0.65) + bob, p.z + side.z * sway);
    }

    @Override
    public boolean update(float dt, ClientWorld w, MinecraftClient mc) {
        t += dt;
        if (!hit) {
            float u = Fx.c01(t / DURATION);
            prevPos = pos;
            pos = path(u);
            Vec3d v = path(Math.min(1f, u + 0.012f)).subtract(pos);
            if (v.lengthSquared() > 1e-8) dir = v.normalize();
            Vec3d d = pos.subtract(prevPos);
            lateral = (float) (d.x * side.x + d.z * side.z) / Math.max(dt, 1e-3f);
            bank = Fx.lerp(bank, Math.max(-0.7f, Math.min(0.7f, lateral * 0.045f)), Math.min(1f, dt * 8f));
            prop += dt * 5200f;
            buzz.setLevel(2.6f, 1.5f + 0.5f * u);
            if (pTick && dist(mc, pos) < 50 && rng.nextInt(3) == 0) {
                w.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 0, 0, 0);
            }
            if (t >= DURATION) explode(w);
        } else {
            sinceHit += dt;
            if (after != null) after.update(dt, w);
        }
        return !(hit && sinceHit > 4.5f && (after == null || after.done()));
    }

    private void explode(ClientWorld w) {
        hit = true;
        buzz.stop();
        after = Blast.detonate(w, target.add(0, 0.2, 0), 1.25f);
        BlockStateParticleEffect carbon = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.BLACK_CONCRETE.getDefaultState());
        for (int i = 0; i < 40; i++) {
            double a = rng.nextDouble() * Math.PI * 2, sp = 0.3 + rng.nextDouble() * 0.9;
            w.addParticle(carbon, aim.x, aim.y, aim.z, Math.cos(a) * sp, 0.2 + rng.nextDouble() * 0.9, Math.sin(a) * sp);
            if (i % 2 == 0) w.addParticle(ParticleTypes.ELECTRIC_SPARK, aim.x, aim.y, aim.z, Math.cos(a) * sp * 1.4, rng.nextDouble() * 0.8, Math.sin(a) * sp * 1.4);
        }
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld w, float partial) {
        if (!hit) {
            Mesh m = new Mesh(ms, vcp, Fx.light(w, pos.x, pos.y, pos.z));
            ms.push();
            ms.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            ms.multiply(new Quaternionf().rotateY(Fx.yawOf(dir)).rotateX(-Fx.pitchOf(dir) + 0.55f).rotateZ(bank));
            ms.scale(SCALE, SCALE, SCALE);
            draw(m, prop, (int) (t * 6) % 2 == 0);
            ms.pop();
            m.finish();
        }
    }

    // ------------------------------------------------------------------ model (+Z = camera side / forward)

    private static final int CARBON = 0x1c1d20, MOTOR = 0x6a6d72, BATT = 0x2d3b57;

    public static void draw(Mesh m, float propDeg, boolean blink) {
        // frame plates
        m.box(-0.13f, -0.04f, -0.24f, 0.13f, -0.01f, 0.24f, CARBON);
        m.box(-0.13f, 0.09f, -0.24f, 0.13f, 0.115f, 0.24f, CARBON);
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2)
                m.box(sx * 0.11f - 0.012f, -0.01f, sz * 0.2f - 0.012f, sx * 0.11f + 0.012f, 0.09f, sz * 0.2f + 0.012f, 0x8e9196);

        // arms, motors, props
        float[] angles = {45f, 135f, 225f, 315f};
        for (int i = 0; i < 4; i++) {
            m.push();
            m.rotY(angles[i]);
            m.box(-0.028f, -0.03f, 0.05f, 0.028f, 0.0f, 0.46f, CARBON);
            m.push();
            m.move(0f, 0f, 0.46f);
            m.rotX(-90f);                               // local +Z is now up
            m.cylinder(-0.03f, 0.07f, 0.05f, 8, MOTOR);
            m.push();
            m.move(0f, 0f, 0.08f);
            m.rotZ((i % 2 == 0 ? 1 : -1) * propDeg);
            m.box(-0.23f, -0.017f, 0f, 0.23f, 0.017f, 0.007f, 0x101113);
            m.pop();
            m.glass = true;
            m.alpha = 50;
            m.cap(0.085f, 0.23f, 0.23f, 14, 0xaaaaaa, 1);
            m.glass = false;
            m.alpha = 255;
            m.pop();
            m.pop();
        }

        // battery with strap
        m.box(-0.085f, 0.115f, -0.2f, 0.085f, 0.205f, 0.13f, BATT);
        m.box(-0.088f, 0.115f, -0.07f, 0.088f, 0.208f, -0.04f, 0xe6c229);
        // camera
        m.box(-0.06f, 0.0f, 0.24f, 0.06f, 0.09f, 0.31f, 0x111214);
        m.box(-0.035f, 0.025f, 0.31f, 0.035f, 0.065f, 0.325f, 0x1b2a52);
        // antenna
        m.box(-0.008f, 0.115f, -0.3f, 0.008f, 0.26f, -0.285f, 0x222222);
        m.box(-0.008f, 0.115f, -0.3f, 0.008f, 0.13f, -0.2f, 0x222222);

        // warhead (strapped under the frame)
        m.push();
        m.move(0f, -0.12f, 0f);
        m.cylinder(-0.26f, 0.22f, 0.07f, 8, 0x55633a);
        m.loft(0.22f, 0.07f, 0.4f, 0.015f, 8, 0x55633a);
        m.box(-0.075f, -0.075f, -0.1f, 0.075f, 0.075f, -0.07f, 0xd8d8d0);
        m.pop();

        // status LEDs
        int old = m.pushEmissive();
        m.box(-0.12f, 0.0f, -0.27f, -0.09f, 0.03f, -0.24f, blink ? 0xff2a2a : 0x550000);
        m.box(0.09f, 0.0f, -0.27f, 0.12f, 0.03f, -0.24f, blink ? 0x2aff4a : 0x005515);
        m.popEmissive(old);
    }
}
