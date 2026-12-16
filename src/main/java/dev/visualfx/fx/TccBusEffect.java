package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.List;

/**
 * A "ТЦК" van drives up with sirens (solid – the player can't walk through it), two officers get out,
 * pick the corpse up, swing it and throw it through the sliding door, climb in, door closes, van leaves.
 *
 * Everything is animated in "park-local" coordinates: local +X = driving direction, local +Z = towards the victim.
 */
public final class TccBusEffect extends KillEffect {
    // ---- timeline (seconds)
    private static final float T_PARK = 3.4f, T_DOOR0 = 3.7f, T_DOOR1 = 4.5f;
    private static final float T_EXIT_A = 4.3f, T_EXIT_B = 4.7f, EXIT_DUR = 0.95f, T_ARRIVE = 6.9f;
    private static final float T_GRAB0 = 7.0f, T_GRAB1 = 7.8f, T_CARRY1 = 9.6f, T_SWING1 = 10.5f, T_THROW1 = 11.1f;
    private static final float T_ENTER_A = 11.1f, T_ENTER_B = 11.55f, ENTER_DUR = 1.1f;
    private static final float T_CLOSE0 = 12.9f, T_CLOSE1 = 13.6f, T_DEPART = 14.0f, T_END = 18.5f;
    private static final float GHOST_START = 1.3f;

    // ---- geometry (local coords)
    private static final float XD = -0.45f;      // sliding-door centre
    private static final float VZ = 3.7f;        // victim distance from van centre line
    private static final float W = 1.2f;         // half width
    private static final float DOOR_Z = 2.45f;   // where the body is held in front of the door
    private static final float LAND_X = -0.95f, LAND_Z = 0.1f, FLOOR = 0.6f;
    private static final float WHEEL_R = 0.45f;

    private static final int BODY = 0x4a5a38, ROOF = 0x586a49, INNER = 0x2b2e30, TRIM = 0x232527, GLASS = 0x141f29;
    private static final int BLUE = 0x0057b7, YELLOW = 0xffd700;

    private final LivingEntity victim;
    private boolean ghostBroken, ghostNormalized;

    private final Vec3d d, r, park;
    private final float vanYawDeg;
    private final float phi0, c0x, c0z, phiCarry;

    private final float[] walk = new float[2], face = new float[2], speed = new float[2];
    private final float[] lastX = new float[2], lastZ = new float[2];
    private boolean sentDoorOpen, sentClose, sentThrow;
    private float vanS, lastS, vanSpeed;
    private final FollowSound siren, engine;

    public TccBusEffect(Vec3d target, Vec3d viewer, LivingEntity victim) {
        super(target, viewer);
        this.victim = victim;
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld w = mc.world;

        // ---- choose the driving direction with the freest road
        double[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int best = 0;
        double bestScore = Double.MAX_VALUE;
        int startIdx = rng.nextInt(4);
        for (int k = 0; k < 4; k++) {
            int i = (startIdx + k) % 4;
            double sc = score(w, target, dirs[i][0], dirs[i][1], viewer);
            if (sc < bestScore) { bestScore = sc; best = i; }
        }
        d = new Vec3d(dirs[best][0], 0, dirs[best][1]);
        r = new Vec3d(-d.z, 0, d.x);
        park = new Vec3d(target.x - d.x * XD - r.x * VZ, target.y, target.z - d.z * XD - r.z * VZ);
        vanYawDeg = (float) Math.toDegrees(Math.atan2(-d.z, d.x));

        // ---- heading of the corpse (head direction) in local coordinates
        Vec3d h0;
        if (victim != null) {
            double th = Math.toRadians(180.0 - victim.bodyYaw);
            h0 = new Vec3d(-Math.cos(th), 0, Math.sin(th));
        } else {
            h0 = Fx.horiz(rng.nextDouble() * Math.PI * 2);
        }
        phi0 = (float) Math.atan2(h0.dotProduct(r), h0.dotProduct(d));
        Vec3d c0 = target.add(h0.multiply(0.9)).subtract(park);
        c0x = (float) c0.dotProduct(d);
        c0z = (float) c0.dotProduct(r);
        // carried lengthwise along the van, pick the direction that needs less turning
        phiCarry = Math.cos(phi0) >= 0 ? 0f : (float) Math.PI;

        for (int i = 0; i < 2; i++) {
            float[] p = officer(i, 0f);
            lastX[i] = p[0];
            lastZ[i] = p[2];
            face[i] = 0f;
        }
        siren = loop(new FollowSound(VfxSounds.SIREN, this::vanWorld, 2.6f, 1.0f));
        engine = loop(new FollowSound(VfxSounds.ENGINE, this::vanWorld, 2.4f, 0.75f));
    }

    private static double score(ClientWorld w, Vec3d T, double dx, double dz, Vec3d viewer) {
        double rx = -dz, rz = dx;
        double px = T.x - dx * XD - rx * VZ, pz = T.z - dz * XD - rz * VZ;
        double sc = 0;
        for (int s = 0; s <= 36; s += 3) {
            for (double lat = -1.0; lat <= 1.0; lat += 1.0) {
                for (int h = 0; h < 3; h++) {
                    double x = px - dx * s + rx * lat, z = pz - dz * s + rz * lat, y = T.y + 0.6 + h;
                    BlockPos bp = BlockPos.ofFloored(x, y, z);
                    if (!w.getBlockState(bp).getCollisionShape(w, bp).isEmpty()) sc += (s == 0 ? 6 : 1);
                }
            }
        }
        double vx = viewer.x - px, vz = viewer.z - pz;
        double lx = vx * dx + vz * dz, lz = vx * rx + vz * rz;
        if (Math.abs(lx) < 4.4 && Math.abs(lz) < 2.0) sc += 40;
        return sc;
    }

    // ------------------------------------------------------------------ van motion

    private float vanOffset(float time) {
        if (time < T_PARK) {
            float u = time / T_PARK;
            return -30f * (1 - u) * (1 - u);
        }
        if (time < T_DEPART) return 0f;
        float k = time - T_DEPART;
        return 0.5f * 7.5f * k * k;
    }

    private Vec3d vanWorld() {
        return park.add(d.multiply(vanOffset(t))).add(0, 1.4, 0);
    }

    private float doorOpen(float time) {
        return Fx.smooth(Fx.seg(time, T_DOOR0, T_DOOR1)) - Fx.smooth(Fx.seg(time, T_CLOSE0, T_CLOSE1));
    }

    // ------------------------------------------------------------------ body + officers choreography

    private static float yFor(float z) {
        return FLOOR * (1f - Fx.smooth(Fx.seg(z, 1.25f, 1.75f)));
    }

    /** {x, y(centre), z, heading} of the corpse in local coords */
    private float[] body(float time) {
        float rest = 0.3f;
        float x = c0x, z = c0z, y = rest, ph = phi0;
        if (time >= T_GRAB0) y = Fx.lerp(rest, 0.95f, Fx.smooth(Fx.seg(time, T_GRAB0, T_GRAB1)));
        if (time >= T_GRAB1) {
            float c = Fx.smooth(Fx.seg(time, T_GRAB1, T_CARRY1));
            x = Fx.lerp(c0x, XD, c);
            z = Fx.lerp(c0z, DOOR_Z, c);
            ph = Fx.lerpAngle(phi0, phiCarry, Fx.smooth(Fx.seg(time, T_GRAB1, T_GRAB1 + 0.9f)));
            y = 0.95f + 0.05f * (float) Math.sin(time * 9f) * (float) Math.sin(c * Math.PI);
        }
        if (time >= T_CARRY1) {
            float u = Fx.seg(time, T_CARRY1, T_SWING1);
            x = XD;
            z = DOOR_Z + 0.28f * (float) Math.sin(u * Math.PI * 4);
            y = 0.95f + 0.22f * (1f - (float) Math.cos(u * Math.PI * 4)) * 0.5f;
            ph = phiCarry;
        }
        if (time >= T_SWING1) {
            float u = Fx.seg(time, T_SWING1, T_THROW1);
            float e = Fx.smooth(u);
            x = Fx.lerp(XD, LAND_X, e);
            z = Fx.lerp(DOOR_Z, LAND_Z, e);
            y = Fx.lerp(0.95f, FLOOR + 0.3f, u) + 0.95f * (float) Math.sin(Math.PI * u);
            ph = Fx.lerpAngle(phiCarry, -(float) Math.PI / 2f, Fx.smooth(Fx.seg(u, 0f, 0.55f)));
        }
        return new float[]{x, y, z, ph};
    }

    /** {x, y, z, bend, armUp} of officer i (0 = head end, 1 = feet end) */
    private float[] officer(int i, float time) {
        float sgn = i == 0 ? 1f : -1f;
        float tExit = i == 0 ? T_EXIT_A : T_EXIT_B;
        float tEnter = i == 0 ? T_ENTER_A : T_ENTER_B;
        float sx = i == 0 ? 0.05f : -0.85f, sz = 0.3f;                 // seat inside the van
        float ex = XD + sgn * 0.55f, ez = 2.35f;                       // just outside the door
        float hx = c0x + sgn * (float) Math.cos(phi0) * 1.25f;         // holding spot at the corpse
        float hz = c0z + sgn * (float) Math.sin(phi0) * 1.25f;
        float endX = i == 0 ? 0.1f : -0.3f, endZ = 0.3f;               // final seat

        float x, z, bend = 0f, arm = 0f;
        if (time < tExit + EXIT_DUR) {
            float u = Fx.seg(time, tExit, tExit + EXIT_DUR);
            if (u < 0.5f) {
                float k = Fx.smooth(u * 2f);
                x = Fx.lerp(sx, sx, k);
                z = Fx.lerp(sz, 1.4f, k);
            } else {
                float k = Fx.smooth((u - 0.5f) * 2f);
                x = Fx.lerp(sx, ex, k);
                z = Fx.lerp(1.4f, ez, k);
            }
        } else if (time < T_ARRIVE) {
            float k = Fx.smooth(Fx.seg(time, tExit + EXIT_DUR, T_ARRIVE));
            x = Fx.lerp(ex, hx, k);
            z = Fx.lerp(ez, hz, k);
        } else if (time < T_SWING1) {
            float[] b = body(time);
            x = b[0] + sgn * (float) Math.cos(b[3]) * 1.25f;
            z = b[2] + sgn * (float) Math.sin(b[3]) * 1.25f;
            float g = Fx.smooth(Fx.seg(time, T_GRAB0, T_GRAB1));
            bend = 40f * g;
            arm = 75f * g;
            if (time >= T_CARRY1) {
                float u = Fx.seg(time, T_CARRY1, T_SWING1);
                bend = 30f + 14f * (float) Math.sin(u * Math.PI * 4);
                arm = 70f + 12f * (float) Math.sin(u * Math.PI * 4);
            }
        } else {
            // release point = where the carry ended
            float rx0 = XD + sgn * (float) Math.cos(phiCarry) * 1.25f;
            float rz0 = DOOR_Z + sgn * (float) Math.sin(phiCarry) * 1.25f;
            float u = Fx.seg(time, T_SWING1, T_THROW1);
            bend = Fx.lerp(30f, -8f, Fx.smooth(u));
            arm = 70f + 40f * (float) Math.sin(Math.PI * u);
            if (time >= T_THROW1) {
                float back = 1f - Fx.smooth(Fx.seg(time, T_THROW1, T_THROW1 + 0.45f));
                bend *= back;
                arm = 70f * back;
            }
            if (time < tEnter) {
                x = rx0;
                z = rz0;
            } else {
                float k = Fx.seg(time, tEnter, tEnter + ENTER_DUR);
                float gx = XD + (i == 0 ? 0.35f : -0.05f), gz = 1.9f;
                if (k < 0.5f) {
                    float q = Fx.smooth(k * 2f);
                    x = Fx.lerp(rx0, gx, q);
                    z = Fx.lerp(rz0, gz, q);
                } else {
                    float q = Fx.smooth((k - 0.5f) * 2f);
                    x = Fx.lerp(gx, endX, q);
                    z = Fx.lerp(gz, endZ, q);
                }
            }
        }
        return new float[]{x, yFor(z), z, bend, arm};
    }

    // ------------------------------------------------------------------ update

    @Override
    public boolean update(float dt, ClientWorld w, MinecraftClient mc) {
        t += dt;

        float s = vanOffset(t);
        vanSpeed = dt > 1e-4f ? Math.abs(s - lastS) / dt : 0f;
        lastS = s;
        vanS = s;
        float fade = 1f - Fx.seg(t, T_END - 2.5f, T_END);
        siren.setLevel(2.6f * fade, 1.0f);
        engine.setLevel(2.4f * fade, 0.75f + Math.min(0.65f, vanSpeed * 0.035f));

        // dust while braking / accelerating
        if (vanSpeed > 3f && dist(mc, park.add(d.multiply(s))) < 60) {
            for (int k = 0; k < 2; k++) {
                Vec3d p = park.add(d.multiply(s - 2.3)).add(r.multiply(k == 0 ? W : -W));
                w.addParticle(ParticleTypes.CLOUD, p.x, p.y + 0.15, p.z, (rng.nextDouble() - 0.5) * 0.04, 0.02, (rng.nextDouble() - 0.5) * 0.04);
            }
        }
        // exhaust at idle / drive-off
        if (t > T_DEPART - 0.4f && t < T_DEPART + 2f && dist(mc, park) < 50) {
            Vec3d p = park.add(d.multiply(s - 3.45));
            w.addParticle(ParticleTypes.SMOKE, p.x, p.y + 0.45, p.z, -d.x * 0.03, 0.01, -d.z * 0.03);
        }

        if (!sentDoorOpen && t >= T_DOOR0) {
            sentDoorOpen = true;
            VfxSounds.play(VfxSounds.DOOR_OPEN, localToWorld(XD, 1.4f, W), 2.2f, 0.6f);
        }
        if (!sentThrow && t >= T_THROW1) {
            sentThrow = true;
            VfxSounds.play(VfxSounds.THUMP, localToWorld(LAND_X, 1.0f, LAND_Z), 2.4f, 0.9f);
        }
        if (!sentClose && t >= T_CLOSE0) {
            sentClose = true;
            VfxSounds.play(VfxSounds.SLAM, localToWorld(XD, 1.4f, W), 2.4f, 0.55f);
        }

        // officer walk cycles
        for (int i = 0; i < 2; i++) {
            float[] p = officer(i, t);
            float dx = p[0] - lastX[i], dz = p[2] - lastZ[i];
            float sp = dt > 1e-4f ? (float) Math.sqrt(dx * dx + dz * dz) / dt : 0f;
            speed[i] = Fx.lerp(speed[i], sp, Math.min(1f, dt * 12f));
            walk[i] += speed[i] * dt * 3.2f;
            float want = face[i];
            if (t >= T_GRAB0 && t < T_THROW1) {
                float[] b = body(t);
                want = (float) Math.toDegrees(Math.atan2(b[0] - p[0], b[2] - p[2]));
            } else if (sp > 0.25f) {
                want = (float) Math.toDegrees(Math.atan2(dx, dz));
            }
            face[i] = Fx.lerpAngle((float) Math.toRadians(face[i]), (float) Math.toRadians(want), Math.min(1f, dt * 10f)) * (180f / (float) Math.PI);
            lastX[i] = p[0];
            lastZ[i] = p[2];
        }
        return t < T_END;
    }

    private Vec3d localToWorld(float lx, float ly, float lz) {
        return park.add(d.multiply(lx)).add(r.multiply(lz)).add(0, ly, 0);
    }

    @Override
    public void colliders(List<Box> out) {
        if (t < T_END - 1f) {
            Vec3d c = park.add(d.multiply(vanS));
            double hx = Math.abs(d.x) > 0.5 ? 3.5 : 1.28;
            double hz = Math.abs(d.x) > 0.5 ? 1.28 : 3.5;
            out.add(new Box(c.x - hx, c.y, c.z - hz, c.x + hx, c.y + 3.0, c.z + hz));
        }
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld w, float partial) {
        Vec3d c = park.add(d.multiply(vanS));
        int light = Fx.light(w, c.x, c.y + 1.5, c.z);
        Mesh m = new Mesh(ms, vcp, light);

        ms.push();
        ms.translate(park.x - cam.x, park.y - cam.y, park.z - cam.z);
        m.rotY(vanYawDeg);

        // van
        m.push();
        m.move(vanS, 0f, 0f);
        drawVan(m, doorOpen(t), -(vanS / WHEEL_R) * (180f / (float) Math.PI), t < T_PARK + 0.6f);
        m.pop();

        // officers
        if (t >= T_DOOR0 && t < T_CLOSE1) {
            for (int i = 0; i < 2; i++) {
                float[] p = officer(i, t);
                float amp = Math.min(34f, speed[i] * 11f);
                m.push();
                m.move(p[0], p[1], p[2]);
                m.rotY(face[i]);
                Humanoid.officer(m, walk[i], amp, p[3], p[4]);
                m.pop();
            }
        }

        // the victim
        boolean showGhost = (victim == null || t >= GHOST_START) && t < T_CLOSE1;
        if (showGhost) {
            float[] b = body(t);
            Vec3d wp = localToWorld(b[0], b[1], b[2]);
            int gl = Fx.light(w, wp.x, wp.y + 0.5, wp.z);
            float alpha = (float) Math.atan2(Math.sin(b[3]), -Math.cos(b[3]));
            m.push();
            m.move(b[0], b[1], b[2]);
            m.rotate(new Quaternionf().rotateY(alpha));
            m.move(0.9f, 0f, 0f);
            boolean ok = false;
            if (victim != null && !ghostBroken) {
                m.finish();
                ok = GhostRenderer.draw(victim, ms, vcp, gl);
                if (!ok) ghostBroken = true;
            }
            if (!ok) {
                m.light = gl;
                m.rotZ(90f);
                Humanoid.civilian(m, 0f, 0f, 0f, 0f);
                m.light = light;
            }
            m.pop();
        }

        ms.pop();
        m.finish();
    }

    // ------------------------------------------------------------------ van model

    private void wallPlus(Mesh m, float x0, float x1, float y0, float y1) {
        m.box(x0, y0, W - 0.06f, x1, y1, W, BODY);
        m.box(x0, y0, W - 0.12f, x1, y1, W - 0.06f, INNER);
    }

    private void stripes(Mesh m, float x0, float x1, float z, float dirZ) {
        float e = 0.012f * dirZ;
        m.box(x0, 0.82f, Math.min(z, z + e), x1, 0.94f, Math.max(z, z + e), BLUE);
        m.box(x0, 0.7f, Math.min(z, z + e), x1, 0.82f, Math.max(z, z + e), YELLOW);
    }

    private void drawVan(Mesh m, float door, float wheelDeg, boolean brake) {
        final float L0 = -3.4f, L1 = 1.9f, T = 0.12f;

        // ground shadow
        m.glass = true;
        m.alpha = 95;
        m.box(-3.3f, 0.012f, -1.1f, 3.55f, 0.02f, 1.1f, 0x000000);
        m.glass = false;
        m.alpha = 255;

        // chassis + floor
        m.box(-3.4f, 0.35f, -W, 3.55f, FLOOR, W, 0x2a2c2e);

        // -Z wall (outer + inner), windows
        m.box(L0, FLOOR, -W, L1, 2.9f, -W + 0.06f, BODY);
        m.box(L0, FLOOR, -W + 0.06f, L1, 2.9f, -W + T, INNER);
        for (float[] win : new float[][]{{-3.1f, -1.6f}, {-1.15f, 0.25f}, {0.55f, 1.65f}}) {
            m.box(win[0], 1.7f, -W - 0.012f, win[1], 2.45f, -W, GLASS);
        }
        stripes(m, L0, L1, -W, -1f);

        // +Z wall: rear piece, front piece, strip over the door opening
        wallPlus(m, L0, -1.2f, FLOOR, 2.9f);
        wallPlus(m, 0.3f, L1, FLOOR, 2.9f);
        wallPlus(m, -1.2f, 0.3f, 2.45f, 2.9f);
        m.box(-3.1f, 1.7f, W, -1.6f, 2.45f, W + 0.012f, GLASS);
        m.box(0.55f, 1.7f, W, 1.65f, 2.45f, W + 0.012f, GLASS);
        stripes(m, L0, -1.2f, W, 1f);
        stripes(m, 0.3f, L1, W, 1f);

        // rear wall
        m.box(L0, FLOOR, -W, L0 + T, 2.9f, W, BODY);
        m.box(L0 + T, FLOOR, -W + T, L0 + T + 0.02f, 2.9f, W - T, INNER);
        m.box(L0 - 0.012f, 1.6f, -0.95f, L0, 2.5f, -0.1f, GLASS);
        m.box(L0 - 0.012f, 1.6f, 0.1f, L0, 2.5f, 0.95f, GLASS);

        // roof + ceiling + cab partition
        m.box(L0, 2.9f, -W, L1, 3.0f, W, ROOF);
        m.box(L0 + T, 2.8f, -W + T, L1, 2.9f, W - T, INNER);
        m.box(L1 - T, FLOOR, -W + T, L1, 2.9f, W - T, INNER);

        // cab + hood
        m.box(L1, FLOOR, -W, 3.0f, 2.35f, W, BODY);
        m.box(3.0f, FLOOR, -W, 3.45f, 1.5f, W, BODY);
        m.box(2.05f, 1.45f, W, 2.85f, 2.2f, W + 0.012f, GLASS);
        m.box(2.05f, 1.45f, -W - 0.012f, 2.85f, 2.2f, -W, GLASS);
        stripes(m, L1, 3.45f, W, 1f);
        stripes(m, L1, 3.45f, -W, -1f);
        m.push();
        m.move(3.0f, 1.92f, 0f);
        m.rotZ(24f);
        m.box(-0.03f, -0.5f, -1.05f, 0.03f, 0.5f, 1.05f, GLASS);
        m.pop();
        m.box(3.45f, 0.75f, -0.9f, 3.47f, 1.3f, 0.9f, 0x1a1b1c);       // grille
        m.box(3.42f, 0.4f, -W - 0.03f, 3.6f, 0.8f, W + 0.03f, 0x1f2124); // bumper
        // mirrors
        m.box(2.9f, 1.7f, W + 0.02f, 3.05f, 2.1f, W + 0.28f, TRIM);
        m.box(2.9f, 1.7f, -W - 0.28f, 3.05f, 2.1f, -W - 0.02f, TRIM);

        // wheels + arches
        for (int sz = -1; sz <= 1; sz += 2) {
            for (float ax : new float[]{2.35f, -2.3f}) {
                m.box(ax - 0.56f, 0.5f, sz * (W - 0.02f) - 0.04f, ax + 0.56f, 0.98f, sz * (W - 0.02f) + 0.04f, 0x151617);
                m.wheelZ(ax, WHEEL_R, sz * (W - 0.1f), WHEEL_R, 0.19f, wheelDeg, 14, 0x161617, 0x8d9096);
            }
        }

        // lights (emissive)
        int old = m.pushEmissive();
        m.box(3.44f, 1.0f, 0.7f, 3.5f, 1.25f, 1.1f, 0xfff0c0);
        m.box(3.44f, 1.0f, -1.1f, 3.5f, 1.25f, -0.7f, 0xfff0c0);
        int tail = brake ? 0xff1a1a : 0x7a1010;
        m.box(L0 - 0.02f, 1.0f, 0.8f, L0, 1.5f, 1.12f, tail);
        m.box(L0 - 0.02f, 1.0f, -1.12f, L0, 1.5f, -0.8f, tail);
        boolean flip = ((int) (t * 4.5f)) % 2 == 0;
        m.box(2.2f, 2.36f, -0.75f, 2.5f, 2.52f, -0.05f, flip ? 0xff2020 : 0x3a0a0a);
        m.box(2.2f, 2.36f, 0.05f, 2.5f, 2.52f, 0.75f, flip ? 0x0a1a55 : 0x2a6bff);
        m.box(L0 + 0.2f, 2.99f, -0.6f, L0 + 0.5f, 3.08f, 0.6f, flip ? 0x2a6bff : 0xff2020);
        if (t > T_PARK && t < T_DEPART) {
            boolean amber = ((int) (t * 2.5f)) % 2 == 0;
            int a = amber ? 0xffa000 : 0x4a3000;
            m.box(3.2f, 0.9f, W + 0.012f, 3.4f, 1.0f, W + 0.03f, a);
            m.box(3.2f, 0.9f, -W - 0.03f, 3.4f, 1.0f, -W - 0.012f, a);
        }
        m.popEmissive(old);
        m.box(2.15f, 2.3f, -0.8f, 2.55f, 2.36f, 0.8f, TRIM);   // light bar base

        // sliding door (slides rearwards on the outside of the body)
        m.push();
        m.move(-1.5f * door, 0f, 0.0f);
        m.box(-1.2f, 0.62f, W, 0.3f, 2.45f, W + 0.07f, BODY);
        m.box(-0.95f, 1.65f, W + 0.07f, 0.05f, 2.3f, W + 0.082f, GLASS);
        stripes(m, -1.2f, 0.3f, W + 0.07f, 1f);
        m.box(0.15f, 1.35f, W + 0.07f, 0.25f, 1.55f, W + 0.1f, TRIM);   // handle
        m.push();
        m.move(XD, 1.28f, W + 0.095f);
        m.text("ТЦК", 0.5f, 0xFFFFFFFF);
        m.pop();
        m.pop();

        // "ТЦК" on the other side and on the back
        m.push();
        m.move(-0.5f, 1.28f, -W - 0.015f);
        m.rotY(180f);
        m.text("ТЦК", 0.5f, 0xFFFFFFFF);
        m.pop();
        m.push();
        m.move(L0 - 0.02f, 1.28f, 0f);
        m.rotY(-90f);
        m.text("ТЦК", 0.5f, 0xFFFFFFFF);
        m.pop();
        m.push();
        m.move(1.0f, 1.28f, W + 0.02f);
        m.text("ТЦК", 0.4f, 0xFFFFFFFF);
        m.pop();
    }
}
