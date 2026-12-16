package dev.visualfx.mixin;

import dev.visualfx.fx.KillEffectManager;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes the TCC bus solid for the local player (client side only). */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "move", at = @At("TAIL"))
    private void visualfx$solidEffects(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self instanceof ClientPlayerEntity player) {
            try {
                KillEffectManager.collide(player);
            } catch (Throwable t) {
                dev.visualfx.VisualFxClient.LOGGER.error("collide failed", t);
            }
        }
    }
}
