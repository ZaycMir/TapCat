package dev.visualfx.fx;

import dev.visualfx.VisualFxConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Tracks kills, owns the running effects, HUD flash and camera shake. */
public final class KillEffectManager {
    private static final List<KillEffect> ACTIVE = new ArrayList<>();
    private static final List<Box> COLLIDERS = new ArrayList<>();
    private static final Random RNG = new Random();

    private static VertexConsumerProvider.Immediate imm;

    public static String lastError = "нет";
    public static int errors;

    private static LivingEntity tracked;
    private static Vec3d lastPos = Vec3d.ZERO;
    private static long trackedSince;

    private static long lastNanos = System.nanoTime();
    private static float flash;
    private static float shake;

    private KillEffectManager() {}

    // ------------------------------------------------------------------ public api

    public static void flash(float strength) { flash = Math.max(flash, Math.min(1f, strength)); }

    public static void shake(float strength) { shake = Math.max(shake, Math.min(3f, strength)); }

    public static float shakeEnergy() { return shake; }
    public static float shakeYaw() { return (RNG.nextFloat() - 0.5f) * 2f * shake * 0.9f; }
    public static float shakePitch() { return (RNG.nextFloat() - 0.5f) * 2f * shake * 0.7f; }

    public static void spawn(MinecraftClient mc, Vec3d at, LivingEntity victim, EffectType type) {
        if (mc.world == null || mc.player == null) return;
        Vec3d viewer = mc.player.getEyePos();
        if (type == EffectType.ALL) {
            for (EffectType t : EffectType.singles()) ACTIVE.add(create(t, at, viewer, victim));
            return;
        }
        EffectType t = type;
        if (t == EffectType.RANDOM) {
            EffectType[] all = EffectType.singles();
            t = all[RNG.nextInt(all.length)];
        }
        ACTIVE.add(create(t, at, viewer, victim));
    }

    private static KillEffect create(EffectType t, Vec3d at, Vec3d viewer, LivingEntity victim) {
        return switch (t) {
            case TCC -> new TccBusEffect(at, viewer, victim);
            case F16 -> new F16Effect(at, viewer);
            case FPV -> new FpvEffect(at, viewer);
            case BAYRAKTAR -> new BayraktarEffect(at, viewer);
            case HIMARS -> new HimarsEffect(at, viewer);
            default -> new ShahedEffect(at, viewer);
        };
    }

    public static void clear() {
        for (KillEffect e : ACTIVE) e.stopSounds();
        ACTIVE.clear();
        COLLIDERS.clear();
        tracked = null;
    }

    /** Pushes the local player out of solid effect geometry (TCC bus). Called from the Entity#move mixin. */
    public static void collide(ClientPlayerEntity p) {
        if (COLLIDERS.isEmpty()) return;
        for (Box b : COLLIDERS) {
            Box pb = p.getBoundingBox();
            if (!pb.intersects(b)) continue;

            double pxp = b.maxX - pb.minX, pxn = pb.maxX - b.minX;
            double pzp = b.maxZ - pb.minZ, pzn = pb.maxZ - b.minZ;
            double pyp = b.maxY - pb.minY;

            double best = Math.min(Math.min(pxp, pxn), Math.min(pzp, pzn));
            double dx = 0, dy = 0, dz = 0;
            if (pyp <= 0.62 && pyp < best + 0.4) {
                dy = pyp + 1.0e-4;
                p.setOnGround(true);
            } else if (best == pxp) dx = pxp + 1.0e-4;
            else if (best == pxn) dx = -pxn - 1.0e-4;
            else if (best == pzp) dz = pzp + 1.0e-4;
            else dz = -pzn - 1.0e-4;

            p.setPosition(p.getX() + dx, p.getY() + dy, p.getZ() + dz);
            Vec3d v = p.getVelocity();
            p.setVelocity(dx != 0 ? 0 : v.x, dy != 0 ? Math.max(0, v.y) : v.y, dz != 0 ? 0 : v.z);
        }
    }

    // ------------------------------------------------------------------ wiring

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && VisualFxConfig.killEffect() && entity instanceof LivingEntity living && living.isAlive()) {
                tracked = living;
                lastPos = living.getPos();
                trackedSince = world.getTime();
            }
            return ActionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null) {
                if (!ACTIVE.isEmpty()) clear();
                return;
            }
            if (tracked == null) return;
            if (!VisualFxConfig.killEffect()) { tracked = null; return; }

            if (tracked.isAlive() && tracked.getHealth() > 0f) lastPos = tracked.getPos();

            boolean dead = tracked.isDead() || tracked.getHealth() <= 0f;
            if (dead) {
                LivingEntity victim = tracked;
                tracked = null;
                spawn(mc, lastPos, victim, VisualFxConfig.effectType());
            } else if (tracked.isRemoved() || mc.world.getTime() - trackedSince > 100) {
                tracked = null;
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());

        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            long now = System.nanoTime();
            float dt = Math.min((now - lastNanos) / 1.0e9f, 0.1f);
            lastNanos = now;
            if (mc.isPaused()) dt = 0f;

            flash = Math.max(0f, flash - dt * 1.7f);
            shake = Math.max(0f, shake - dt * 2.2f);

            COLLIDERS.clear();
            if (ACTIVE.isEmpty() || mc.world == null) return;

            MatrixStack src = ctx.matrixStack();
            if (src == null) return;
            // isolated matrix stack + isolated vertex buffers: an exception inside an effect can no
            // longer leave the game's own stack / buffers in a broken state
            MatrixStack ms = new MatrixStack();
            ms.peek().getPositionMatrix().set(src.peek().getPositionMatrix());
            ms.peek().getNormalMatrix().set(src.peek().getNormalMatrix());
            if (imm == null) imm = VertexConsumerProvider.immediate(new BufferAllocator(1 << 18));
            VertexConsumerProvider vcp = imm;
            Vec3d cam = ctx.camera().getPos();

            for (int i = ACTIVE.size() - 1; i >= 0; i--) {
                KillEffect e = ACTIVE.get(i);
                boolean alive;
                try {
                    e.stepParticles(dt);
                    alive = e.update(dt, mc.world, mc);
                    if (alive) {
                        e.render(ms, vcp, cam, mc.world, dt);
                    }
                } catch (Throwable ex) {
                    dev.visualfx.VisualFxClient.LOGGER.error("Kill effect failed, removing it", ex);
                    errors++;
                    StackTraceElement[] st = ex.getStackTrace();
                    lastError = e.getClass().getSimpleName() + ": " + ex + (st.length > 0 ? " @ " + st[0] : "");
                    if (mc.player != null) {
                        mc.player.sendMessage(net.minecraft.text.Text.literal("[VisualFX] ошибка эффекта " + lastError), false);
                    }
                    alive = false;
                }
                if (!alive) {
                    e.stopSounds();
                    ACTIVE.remove(i);
                } else {
                    e.colliders(COLLIDERS);
                }
            }
            try {
                imm.draw();
            } catch (Throwable ex) {
                dev.visualfx.VisualFxClient.LOGGER.error("Kill effect draw failed", ex);
                imm = null;
            }
        });

        HudRenderCallback.EVENT.register((ctx, tick) -> {
            if (flash <= 0.01f) return;
            int a = (int) (Math.min(1f, flash) * 170f);
            ctx.fill(0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), (a << 24) | 0xFFE6B8);
        });
    }
}
