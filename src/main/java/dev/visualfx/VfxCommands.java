package dev.visualfx;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.visualfx.fx.EffectType;
import dev.visualfx.fx.KillEffectManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class VfxCommands {
    private VfxCommands() {}

    /** Spawns the currently selected effect where the player is looking (or ~40 blocks ahead). */
    public static void testStrike(MinecraftClient mc) {
        testStrike(mc, VisualFxConfig.effectType());
    }

    public static void testStrike(MinecraftClient mc, EffectType type) {
        if (mc.player == null || mc.world == null) return;
        HitResult hit = mc.player.raycast(64.0, 0.0f, false);
        Vec3d at;
        if (hit.getType() == HitResult.Type.MISS) {
            at = mc.player.getEyePos().add(mc.player.getRotationVec(1.0f).multiply(40.0));
        } else {
            at = hit.getPos();
        }
        KillEffectManager.spawn(mc, at, null, type);
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            List<String> names = new ArrayList<>();
            for (EffectType t : EffectType.values()) names.add(t.name().toLowerCase());

            dispatcher.register(ClientCommandManager.literal("visualfx")
                    .then(ClientCommandManager.literal("test")
                            .executes(ctx -> {
                                testStrike(MinecraftClient.getInstance());
                                ctx.getSource().sendFeedback(Text.literal("VisualFX: эффект запущен"));
                                return 1;
                            })
                            .then(ClientCommandManager.argument("effect", StringArgumentType.word())
                                    .suggests((c, b) -> CommandSource.suggestMatching(names, b))
                                    .executes(ctx -> {
                                        EffectType t = EffectType.byName(StringArgumentType.getString(ctx, "effect"));
                                        testStrike(MinecraftClient.getInstance(), t);
                                        ctx.getSource().sendFeedback(Text.literal("VisualFX: эффект " + t.title()));
                                        return 1;
                                    })))
                    .then(ClientCommandManager.literal("effect")
                            .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                    .suggests((c, b) -> CommandSource.suggestMatching(names, b))
                                    .executes(ctx -> {
                                        EffectType t = EffectType.byName(StringArgumentType.getString(ctx, "name"));
                                        VisualFxConfig.setEffectType(t);
                                        VisualFxConfig.save();
                                        ctx.getSource().sendFeedback(Text.literal("VisualFX: выбран эффект " + t.title()));
                                        return 1;
                                    })))
                    .then(ClientCommandManager.literal("debug")
                            .executes(ctx -> {
                                ctx.getSource().sendFeedback(Text.literal("VisualFX debug: рука вызвана " + VisualFxConfig.handCalls
                                        + " раз; размер R/L " + VisualFxConfig.scale(true) + "/" + VisualFxConfig.scale(false)
                                        + "; сдвиг R/L " + VisualFxConfig.offsetX(true) + "/" + VisualFxConfig.offsetX(false)
                                        + "; ошибок эффектов " + KillEffectManager.errors + "; последняя: " + KillEffectManager.lastError));
                                return 1;
                            }))
                    .then(ClientCommandManager.literal("scale")
                            .then(ClientCommandManager.argument("hand", StringArgumentType.word())
                                    .suggests((c, b) -> CommandSource.suggestMatching(List.of("right", "left"), b))
                                    .then(ClientCommandManager.argument("value", FloatArgumentType.floatArg(VisualFxConfig.MIN_SCALE, VisualFxConfig.MAX_SCALE))
                                            .executes(ctx -> {
                                                boolean right = !StringArgumentType.getString(ctx, "hand").equalsIgnoreCase("left");
                                                float v = FloatArgumentType.getFloat(ctx, "value");
                                                VisualFxConfig.setScale(right, v);
                                                VisualFxConfig.save();
                                                ctx.getSource().sendFeedback(Text.literal("VisualFX: размер " + (right ? "правой" : "левой") + " руки " + v));
                                                return 1;
                                            }))))
                    .then(ClientCommandManager.literal("offset")
                            .then(ClientCommandManager.argument("hand", StringArgumentType.word())
                                    .suggests((c, b) -> CommandSource.suggestMatching(List.of("right", "left"), b))
                                    .then(ClientCommandManager.argument("value", FloatArgumentType.floatArg(-VisualFxConfig.MAX_OFFSET, VisualFxConfig.MAX_OFFSET))
                                            .executes(ctx -> {
                                                boolean right = !StringArgumentType.getString(ctx, "hand").equalsIgnoreCase("left");
                                                float v = FloatArgumentType.getFloat(ctx, "value");
                                                VisualFxConfig.setOffsetX(right, v);
                                                VisualFxConfig.save();
                                                ctx.getSource().sendFeedback(Text.literal("VisualFX: сдвиг " + (right ? "правой" : "левой") + " руки " + v));
                                                return 1;
                                            }))))
                    .then(ClientCommandManager.literal("reset")
                            .executes(ctx -> {
                                VisualFxConfig.resetViewmodel();
                                ctx.getSource().sendFeedback(Text.literal("VisualFX: размер и позиция сброшены"));
                                return 1;
                            }))
                    .then(ClientCommandManager.literal("killeffect")
                            .then(ClientCommandManager.argument("enabled", BoolArgumentType.bool())
                                    .executes(ctx -> {
                                        boolean on = BoolArgumentType.getBool(ctx, "enabled");
                                        VisualFxConfig.setKillEffect(on);
                                        VisualFxConfig.save();
                                        ctx.getSource().sendFeedback(Text.literal("VisualFX: кил-эффект " + (on ? "включён" : "выключен")));
                                        return 1;
                                    })))
                    .then(ClientCommandManager.literal("volume")
                            .then(ClientCommandManager.argument("value", FloatArgumentType.floatArg(0.1f, 1.5f))
                                    .executes(ctx -> {
                                        float v = FloatArgumentType.getFloat(ctx, "value");
                                        VisualFxConfig.setEffectVolume(v);
                                        VisualFxConfig.save();
                                        ctx.getSource().sendFeedback(Text.literal("VisualFX: громкость " + v));
                                        return 1;
                                    }))));
        });
    }
}
