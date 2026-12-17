package dev.strikefx;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class StrikeCommands {
    private StrikeCommands() {}

    private static final Map<UUID, Vec3d> MARKS = new HashMap<>();
    private static final SimpleCommandExceptionType NO_BLOCK =
            new SimpleCommandExceptionType(Text.literal("Ты не смотришь на блок (дальше 400 блоков или небо)"));
    private static final SimpleCommandExceptionType NO_MARK =
            new SimpleCommandExceptionType(Text.literal("Метки нет. Сначала: /strike mark"));

    public static void register(CommandDispatcher<ServerCommandSource> d) {
        LiteralArgumentBuilder<ServerCommandSource> strike = CommandManager.literal("strike")
                .requires(s -> s.hasPermissionLevel(2));

        for (StrikeType t : StrikeType.values()) {
            strike.then(CommandManager.literal(t.id)
                    .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                            .executes(ctx -> fire(ctx, t, Vec3ArgumentType.getVec3(ctx, "pos"))))
                    .then(CommandManager.literal("look")
                            .executes(ctx -> fire(ctx, t, lookTarget(ctx))))
                    .then(CommandManager.literal("mark")
                            .executes(ctx -> fire(ctx, t, markTarget(ctx)))));
        }

        strike.then(CommandManager.literal("mark").executes(ctx -> {
            Vec3d p = lookTarget(ctx);
            MARKS.put(ctx.getSource().getPlayerOrThrow().getUuid(), p);
            reply(ctx, String.format("Метка поставлена: %.0f %.0f %.0f. Дальше: /strike <тип> mark", p.x, p.y, p.z));
            return 1;
        }));

        strike.then(CommandManager.literal("clear").executes(ctx -> {
            int n = Shots.count();
            Shots.clear();
            Tasks.clear();
            Destruction.clear();
            reply(ctx, "Остановлено ракет и дронов: " + n);
            return 1;
        }));

        strike.then(CommandManager.literal("status").executes(ctx -> {
            reply(ctx, "В полёте: " + Shots.count() + ", ПВО: " + AirDefense.count()
                    + ", разрушение блоков: " + (StrikeConfig.breakBlocks() ? "вкл" : "выкл")
                    + ", размер воронок: x" + StrikeConfig.scale()
                    + ", меткость ПВО: x" + StrikeConfig.pvoSkill());
            return 1;
        }));

        strike.then(CommandManager.literal("config")
                .then(CommandManager.literal("blocks")
                        .then(CommandManager.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                            boolean on = BoolArgumentType.getBool(ctx, "on");
                            StrikeConfig.setBreakBlocks(on);
                            reply(ctx, "Разрушение блоков: " + (on ? "включено" : "выключено"));
                            return 1;
                        })))
                .then(CommandManager.literal("scale")
                        .then(CommandManager.argument("value", DoubleArgumentType.doubleArg(0.3, 3.0)).executes(ctx -> {
                            double v = DoubleArgumentType.getDouble(ctx, "value");
                            StrikeConfig.setScale(v);
                            reply(ctx, "Размер воронок: x" + v);
                            return 1;
                        })))
                .then(CommandManager.literal("pvo")
                        .then(CommandManager.argument("value", DoubleArgumentType.doubleArg(0.0, 1.5)).executes(ctx -> {
                            double v = DoubleArgumentType.getDouble(ctx, "value");
                            StrikeConfig.setPvoSkill(v);
                            reply(ctx, "Меткость ПВО: x" + v + " (0 = не попадает, 1 = обычная)");
                            return 1;
                        }))));
        d.register(strike);

        LiteralArgumentBuilder<ServerCommandSource> pvo = CommandManager.literal("pvo")
                .requires(s -> s.hasPermissionLevel(2));
        pvo.then(CommandManager.literal("add")
                .executes(ctx -> addSite(ctx, ctx.getSource().getPosition()))
                .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                        .executes(ctx -> addSite(ctx, Vec3ArgumentType.getVec3(ctx, "pos")))));
        pvo.then(CommandManager.literal("remove")
                .executes(ctx -> removeSite(ctx, ctx.getSource().getPosition()))
                .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                        .executes(ctx -> removeSite(ctx, Vec3ArgumentType.getVec3(ctx, "pos")))));
        pvo.then(CommandManager.literal("clear").executes(ctx -> {
            reply(ctx, "Удалено позиций ПВО: " + AirDefense.clearAll());
            return 1;
        }));
        pvo.then(CommandManager.literal("list").executes(ctx -> {
            var list = AirDefense.describe();
            reply(ctx, list.isEmpty() ? "ПВО нет. Поставить: /pvo add" : "ПВО (" + list.size() + "):\n" + String.join("\n", list));
            return 1;
        }));
        d.register(pvo);

        LiteralArgumentBuilder<ServerCommandSource> veh = CommandManager.literal("vehicle")
                .requires(s -> s.hasPermissionLevel(2));
        veh.then(CommandManager.literal("spawn")
                .then(CommandManager.literal("f16")
                        .executes(ctx -> spawnF16(ctx, frontOfPlayer(ctx)))
                        .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                                .executes(ctx -> spawnF16(ctx, Vec3ArgumentType.getVec3(ctx, "pos")))))
                .then(CommandManager.literal("tank")
                        .executes(ctx -> spawnGround(ctx, frontOfPlayer(ctx), GroundVehicle.TANK))
                        .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                                .executes(ctx -> spawnGround(ctx, Vec3ArgumentType.getVec3(ctx, "pos"), GroundVehicle.TANK))))
                .then(CommandManager.literal("btr")
                        .executes(ctx -> spawnGround(ctx, frontOfPlayer(ctx), GroundVehicle.BTR))
                        .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                                .executes(ctx -> spawnGround(ctx, Vec3ArgumentType.getVec3(ctx, "pos"), GroundVehicle.BTR)))));
        veh.then(CommandManager.literal("ride").executes(ctx -> {
            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
            Vehicle v = Vehicles.nearest(ctx.getSource().getWorld(), p.getPos(), 14.0);
            if (v == null) {
                ctx.getSource().sendError(Text.literal("Рядом (14 блоков) нет техники. Создать: /vehicle spawn f16"));
                return 0;
            }
            return v.board(p) ? 1 : 0;
        }));
        veh.then(CommandManager.literal("clear").executes(ctx -> {
            int n = Vehicles.count();
            Vehicles.clear();
            reply(ctx, "Техники убрано: " + n);
            return 1;
        }));
        veh.then(CommandManager.literal("list").executes(ctx -> {
            var list = Vehicles.describe();
            reply(ctx, list.isEmpty() ? "Техники нет. Создать: /vehicle spawn f16" : "Техника (" + list.size() + "):\n" + String.join("\n", list));
            return 1;
        }));
        d.register(veh);
    }

    private static Vec3d frontOfPlayer(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        HitResult hit = p.raycast(8.0, 0.0f, false);
        if (hit.getType() == HitResult.Type.BLOCK) return hit.getPos().add(0, 1.3, 0);
        return p.getEyePos().add(p.getRotationVec(1.0f).multiply(6.0)).add(0, -1.0, 0);
    }

    private static int spawnGround(CommandContext<ServerCommandSource> ctx, Vec3d pos, GroundVehicle.Spec spec) {
        ServerWorld w = ctx.getSource().getWorld();
        if (!w.isChunkLoaded(BlockPos.ofFloored(pos))) {
            ctx.getSource().sendError(Text.literal("Место в незагруженном чанке"));
            return 0;
        }
        ServerPlayerEntity p = ctx.getSource().getPlayer();
        Vehicles.boardLater(Vehicles.spawnGround(w, pos, p != null ? p.getYaw() : 0f, spec), p);
        reply(ctx, spec.name() + " создан. Сесть: правый клик или /vehicle ride");
        return 1;
    }

    private static int spawnF16(CommandContext<ServerCommandSource> ctx, Vec3d pos) throws CommandSyntaxException {
        ServerWorld w = ctx.getSource().getWorld();
        if (!w.isChunkLoaded(BlockPos.ofFloored(pos))) {
            ctx.getSource().sendError(Text.literal("Место в незагруженном чанке"));
            return 0;
        }
        ServerPlayerEntity p = ctx.getSource().getPlayer();
        float yaw = p != null ? p.getYaw() : 0f;
        Vehicles.boardLater(Vehicles.spawnF16(w, pos, yaw), p);
        reply(ctx, "F-16 создан. Сесть: правый клик по самолёту или /vehicle ride");
        return 1;
    }

    private static void reply(CommandContext<ServerCommandSource> ctx, String msg) {
        ctx.getSource().sendFeedback(() -> Text.literal(msg), true);
    }

    private static Vec3d lookTarget(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        HitResult hit = p.raycast(400.0, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            throw NO_BLOCK.create();
        }
        return hit.getPos();
    }

    private static Vec3d markTarget(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        Vec3d m = MARKS.get(ctx.getSource().getPlayerOrThrow().getUuid());
        if (m == null) throw NO_MARK.create();
        return m;
    }

    private static int fire(CommandContext<ServerCommandSource> ctx, StrikeType t, Vec3d target) {
        ServerWorld w = ctx.getSource().getWorld();
        if (!w.isChunkLoaded(BlockPos.ofFloored(target))) {
            ctx.getSource().sendError(Text.literal("Цель в незагруженном чанке. Подойди ближе."));
            return 0;
        }
        String msg = Strikes.launch(w, t, target);
        reply(ctx, String.format("%s -> %.0f %.0f %.0f", msg, target.x, target.y, target.z));
        return 1;
    }

    private static int addSite(CommandContext<ServerCommandSource> ctx, Vec3d pos) {
        AirDefense.add(ctx.getSource().getWorld(), pos);
        reply(ctx, String.format("ПВО поставлена: %.0f %.0f %.0f (радиус ~115 блоков)", pos.x, pos.y, pos.z));
        return 1;
    }

    private static int removeSite(CommandContext<ServerCommandSource> ctx, Vec3d pos) {
        boolean ok = AirDefense.removeNear(ctx.getSource().getWorld(), pos, 8.0);
        if (!ok) {
            ctx.getSource().sendError(Text.literal("Рядом (8 блоков) нет ПВО"));
            return 0;
        }
        reply(ctx, "ПВО убрана");
        return 1;
    }
}
