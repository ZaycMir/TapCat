package dev.visualfx.mixin;

import dev.visualfx.VisualFxConfig;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scales / shifts the first-person hand + item (client only, purely visual). */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void visualfx$begin(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                                VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        VisualFxConfig.handCalls++;
        boolean right = (hand == Hand.MAIN_HAND) == (player.getMainArm() == Arm.RIGHT);
        float scale = VisualFxConfig.scale(right);
        float offX = VisualFxConfig.offsetX(right);
        float side = right ? 1.0f : -1.0f;

        matrices.push();
        // anchor close to where the hand sits on screen, so scaling grows from the hand
        float ax = side * 0.56f, ay = -0.52f, az = -0.72f;
        matrices.translate(offX, 0.0f, 0.0f);
        matrices.translate(ax, ay, az);
        matrices.scale(scale, scale, scale);
        matrices.translate(-ax, -ay, -az);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void visualfx$end(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                              float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                              VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
