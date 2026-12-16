package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;

/**
 * Renders the (already removed) corpse of the killed entity with the vanilla entity renderer so the
 * TCC officers carry the REAL player / mob model. Kept in its own tiny class: it is the only place
 * that touches EntityRenderDispatcher.
 */
public final class GhostRenderer {
    private GhostRenderer() {}

    /** Put the entity into a neutral "lying on its side, head towards -X" pose. */
    public static void normalize(LivingEntity e) {
        e.bodyYaw = 180f;
        e.prevBodyYaw = 180f;
        e.headYaw = 180f;
        e.prevHeadYaw = 180f;
        e.setPitch(0f);
        e.prevPitch = 0f;
        e.deathTime = 20;
        e.hurtTime = 0;
    }

    /** @return false if vanilla rendering threw, caller then falls back to the procedural mannequin */
    public static boolean draw(LivingEntity e, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        try {
            normalize(e);
            MinecraftClient.getInstance().getEntityRenderDispatcher().render(e, 0.0, 0.0, 0.0, 0.0f, ms, vcp, light);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
