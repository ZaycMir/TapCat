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

/** Loitering-munition dive: comes from the sky, dives onto the spot of the kill, leaves burning wreckage. */
public final class ShahedEffect extends KillEffect {
    private static final float FLIGHT = 2.9f;
    private static final float SCALE = 1.7f;

    private final Vec3d start, ctrl;
    private Vec3d pos, dir = new Vec3d(0, -1, 0);
    private boolean hit, whistled;
    private float sinceHit, prop;
    private Blast.Aftermath after;
    private final FollowSound hum;
    private final List<Piece> pieces = new ArrayList<>();

    private static final class Piece {
        Vec3d p, v;
        float rx, ry, rz, vrx, vry, vrz;
        int kind;
        boolean landed;
    }

    public ShahedEffect(Vec3d target, Vec3d viewer) {
        super(target, viewer);
        MinecraftClient mc = MinecraftClient.getInstance();
        double base = rng.nextDouble() * Math.PI * 2;
        if (mc.player != null) {
            Vec3d look = mc.player.getRotationVec(1f);
            base = Math.atan2(look.z, look.x) + (rng.nextDouble() - 0.5) * 1.2;
        }
        Vec3d h = Fx.horiz(base);
        start = target.add(h.multiply(88)).add(0, 58, 0);
        ctrl = target.add(h.multiply(30)).add(0, 62, 0);
        pos = start;
        hum = loop(new FollowSound(VfxSounds.DRONE_LOOP, () -> pos, 3.2f, 0.9f));
    }

    private Vec3d bez(float u) {
        double a = 1 - u;
        return start.multiply(a * a).add(ctrl.multiply(2 * a * u)).add(target.multiply(u * u));
    }

    private float progress() { return (float) Math.pow(Fx.c01(t / FLIGHT), 1.18); }

    @Override
    public boolean update(float dt, ClientWorld w, MinecraftClient mc) {
        t += dt;
        if (!hit) {
            float u = progress();
            pos = bez(u);
            dir = bez(Math.min(1f, u + 0.01f)).subtract(pos);
            if (dir.lengthSquared() < 1e-8) dir = new Vec3d(0, -1, 0);
            dir = dir.normalize();
            prop += dt * 3600f;
            hum.setLevel(3.2f, 0.9f + 0.6f * u);

            if (pTick && dist(mc, pos) < 90) {
                Vec3d tail = pos.subtract(dir.multiply(2.6));
                w.addParticle(ParticleTypes.SMOKE, tail.x, tail.y, tail.z, 0, 0, 0);
                if (rng.nextInt(3) == 0) w.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, tail.x, tail.y, tail.z, 0, 0.01, 0);
            }
            if (u > 0.5f && !whistled) {
                whistled = true;
                VfxSounds.play(VfxSounds.DIVE_WHISTLE, pos.lerp(target, 0.5), 4.0f, 1.0f);
            }
            if (t >= FLIGHT) impact(w);
        } else {
            sinceHit += dt;
            if (after != null) after.update(dt, w);
            for (Piece p : pieces) stepPiece(p, dt, w);
        }
        return !(hit && sinceHit > 7.0f && (after == null || after.done()));
    }

    private void impact(ClientWorld w) {
        hit = true;
        hum.stop();
        after = Blast.detonate(w, target, 2.0f);
        int[] kinds = {0, 1, 2, 3, 4, 4, 5};
        for (int k : kinds) {
            Piece p = new Piece();
            p.kind = k;
            p.p = target.add(0, 0.6, 0);
            double a = rng.nextDouble() * Math.PI * 2, sp = 3 + rng.nextDouble() * 8;
            p.v = new Vec3d(Math.cos(a) * sp, 7 + rng.nextDouble() * 9, Math.sin(a) * sp);
            p.rx = rng.nextFloat() * 360; p.ry = rng.nextFloat() * 360; p.rz = rng.nextFloat() * 360;
            p.vrx = (rng.nextFloat() - 0.5f) * 700; p.vry = (rng.nextFloat() - 0.5f) * 700; p.vrz = (rng.nextFloat() - 0.5f) * 700;
            pieces.add(p);
        }
    }

    private void stepPiece(Piece p, float dt, ClientWorld w) {
        if (p.landed) {
            if (pTick && sinceHit < 5.5f && rng.nextInt(4) == 0) w.addParticle(ParticleTypes.SMOKE, p.p.x, p.p.y + 0.2, p.p.z, 0, 0.03, 0);
            return;
        }
        p.v = p.v.add(0, -22 * dt, 0);
        p.p = p.p.add(p.v.multiply(dt));
        p.rx += p.vrx * dt; p.ry += p.vry * dt; p.rz += p.vrz * dt;
        if (pTick && rng.nextInt(2) == 0) w.addParticle(sinceHit < 1.6f ? ParticleTypes.FLAME : ParticleTypes.SMOKE, p.p.x, p.p.y, p.p.z, 0, 0.02, 0);
        if (p.p.y <= target.y + 0.15 && p.v.y < 0) {
            p.p = new Vec3d(p.p.x, target.y + 0.15, p.p.z);
            if (p.v.y > -4) {
                p.landed = true;
                p.rx = 0; p.rz = 0;
            } else {
                p.v = new Vec3d(p.v.x * 0.55, -p.v.y * 0.3, p.v.z * 0.55);
                p.vrx *= 0.4f; p.vry *= 0.4f; p.vrz *= 0.4f;
            }
        }
    }

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld w, float partial) {
        Mesh m = new Mesh(ms, vcp, Fx.light(w, target.x, target.y + 3, target.z));
        if (!hit) {
            m.light = Fx.light(w, pos.x, pos.y, pos.z);
            ms.push();
            ms.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            ms.multiply(new Quaternionf().rotateY(Fx.yawOf(dir)).rotateX(-Fx.pitchOf(dir)));
            ms.scale(SCALE, SCALE, SCALE);
            drawModel(m, prop);
            ms.pop();
        } else {
            for (Piece p : pieces) {
                ms.push();
                ms.translate(p.p.x - cam.x, p.p.y - cam.y, p.p.z - cam.z);
                m.rotY(p.ry);
                m.rotX(p.rx);
                m.rotZ(p.rz);
                ms.scale(SCALE, SCALE, SCALE);
                drawPiece(m, p.kind);
                ms.pop();
            }
        }
        m.finish();
    }

    // ------------------------------------------------------------------ model

    private static final int BODY = 0xd6d8d2, DARK = 0x8f928a, NOSE = 0x6f7269, BLACK = 0x2b2c2b;

    public static void drawModel(Mesh m, float propDeg) {
        // fuselage
        m.loft(-1.55f, 0.09f, -1.15f, 0.15f, 10, BODY);
        m.loft(-1.15f, 0.15f, 0.85f, 0.17f, 10, BODY);
        m.loft(0.85f, 0.17f, 1.8f, 0.03f, 10, NOSE);
        m.loft(0.84f, 0.172f, 1.0f, 0.172f, 10, DARK);
        // delta wing
        m.slab(new float[]{0f, 0.95f, -1.3f, -1.5f, -1.3f, -1.75f, 1.3f, -1.75f, 1.3f, -1.5f}, -0.03f, 0.03f, BODY);
        m.box(-0.012f, -0.001f, -1.7f, 0.012f, 0.032f, 0.9f, DARK);
        // winglets
        m.box(1.27f, -0.3f, -1.78f, 1.33f, 0.3f, -1.38f, DARK);
        m.box(-1.33f, -0.3f, -1.78f, -1.27f, 0.3f, -1.38f, DARK);
        // engine + prop
        m.cylinder(-1.7f, -1.52f, 0.1f, 10, BLACK);
        m.push();
        m.move(0f, 0f, -1.72f);
        m.rotZ(propDeg);
        m.box(-0.52f, -0.04f, -0.012f, 0.52f, 0.04f, 0.012f, BLACK);
        m.pop();
        m.glass = true;
        m.alpha = 55;
        m.cap(-1.735f, 0.52f, 0.52f, 18, 0x888888, -1);
        m.glass = false;
        m.alpha = 255;
    }

    private static void drawPiece(Mesh m, int kind) {
        switch (kind) {
            case 0 -> {
                m.loft(0f, 0.17f, 0.9f, 0.03f, 10, NOSE);
                m.cap(0f, 0.17f, 0.17f, 10, DARK, -1);
            }
            case 1 -> {
                m.loft(-0.6f, 0.15f, 0.6f, 0.17f, 10, BODY);
                m.cap(-0.6f, 0.15f, 0.15f, 10, BLACK, -1);
                m.cap(0.6f, 0.17f, 0.17f, 10, BLACK, 1);
            }
            case 2 -> m.slab(new float[]{0f, 0.5f, -1.3f, -0.9f, -1.3f, -1.15f, 0f, -1.15f}, -0.03f, 0.03f, BODY);
            case 3 -> m.slab(new float[]{0f, 0.5f, 0f, -1.15f, 1.3f, -1.15f, 1.3f, -0.9f}, -0.03f, 0.03f, BODY);
            case 4 -> m.box(-0.03f, -0.3f, -0.2f, 0.03f, 0.3f, 0.2f, DARK);
            default -> {
                m.cylinder(-0.1f, 0.1f, 0.1f, 10, BLACK);
                m.box(-0.5f, -0.04f, 0.1f, 0.5f, 0.04f, 0.12f, BLACK);
            }
        }
    }
}
