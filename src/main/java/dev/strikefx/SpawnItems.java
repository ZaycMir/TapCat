package dev.strikefx;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Creative inventory page "StrikeFX". The entries are plain vanilla items (paper) that only carry a
 * custom tag and another item's model, so a server with this mod still accepts vanilla clients.
 * Right click a block = spawn / fire there. Strike items also work on the air (fire where you look).
 */
public final class SpawnItems {
    private SpawnItems() {}

    public static final String KEY = "strikefx";

    private record Entry(String id, String name, String desc, String model, Formatting color) {}

    private static final Entry[] ENTRIES = {
            new Entry("veh_f16", "F-16", "ПКМ по блоку: создать самолёт. Сесть: ПКМ по нему", "elytra", Formatting.AQUA),
            new Entry("veh_tank", "Танк", "ПКМ по блоку: создать танк с башней и пушкой", "tnt_minecart", Formatting.GREEN),
            new Entry("veh_btr", "БТР", "ПКМ по блоку: создать БТР с пулемётной башней", "furnace_minecart", Formatting.GREEN),
            new Entry("pvo", "ПВО", "ПКМ по блоку: поставить позицию ПВО", "crossbow", Formatting.YELLOW),
            new Entry("s_cruise", "Крылатая ракета", "ПКМ: запуск. Ты сидишь в ракете: мышь = курс, W/S = скорость, Пробел = подрыв", "firework_rocket", Formatting.RED),
            new Entry("s_ballistic", "Баллистическая ракета", "ПКМ: запуск. Очень быстрая, управляешь сам: мышь, W/S, Пробел = подрыв", "fire_charge", Formatting.RED),
            new Entry("s_himars", "ХАЙМАРС (залп)", "ПКМ: запуск ракеты ХАЙМАРС, управляешь сам", "firework_star", Formatting.RED),
            new Entry("s_fpv", "FPV-дрон", "ПКМ: запуск. Ты за штурвалом FPV-дрона: мышь = курс, W/S = скорость", "ender_eye", Formatting.RED),
            new Entry("s_shahed", "Шахед", "ПКМ: запуск. Управляешь Шахедом сам, Пробел = подрыв", "phantom_membrane", Formatting.RED),
            new Entry("s_f16", "F-16: бомбардировка", "ПКМ: пролёт и бомба туда, куда смотришь", "feather", Formatting.RED),
    };

    private static ItemStack make(Entry e) {
        ItemStack s = new ItemStack(Items.PAPER);
        NbtCompound n = new NbtCompound();
        n.putString(KEY, e.id());
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
        s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(e.name()).formatted(e.color()));
        s.set(DataComponentTypes.ITEM_MODEL, Identifier.of("minecraft", e.model()));
        s.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal(e.desc()).formatted(Formatting.GRAY))));
        return s;
    }

    private static String idOf(ItemStack st) {
        if (st.isEmpty() || !st.isOf(Items.PAPER)) return null;
        NbtComponent c = st.get(DataComponentTypes.CUSTOM_DATA);
        if (c == null) return null;
        String id = c.copyNbt().getString(KEY);
        return id == null || id.isEmpty() ? null : id;
    }

    public static void register() {
        ItemGroup group = FabricItemGroup.builder()
                .displayName(Text.literal("StrikeFX"))
                .icon(() -> make(ENTRIES[4]))
                .entries((ctx, entries) -> {
                    List<ItemStack> list = new ArrayList<>();
                    for (Entry e : ENTRIES) list.add(make(e));
                    for (ItemStack s : list) entries.add(s);
                })
                .build();
        Registry.register(Registries.ITEM_GROUP, Identifier.of(StrikeFxMod.MOD_ID, "main"), group);

        UseBlockCallback.EVENT.register(SpawnItems::onUseBlock);
        UseItemCallback.EVENT.register(SpawnItems::onUseItem);
    }

    // ------------------------------------------------------------------ use

    private static boolean allowed(ServerPlayerEntity p) {
        return p.isCreative() || p.hasPermissionLevel(2);
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
        if (world.isClient || !(player instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld sw)) return ActionResult.PASS;
        ItemStack st = sp.getStackInHand(hand);
        String id = idOf(st);
        if (id == null) return ActionResult.PASS;
        if (!allowed(sp)) {
            sp.sendMessage(Text.literal("Только в креативе или для операторов"), true);
            return ActionResult.SUCCESS;
        }

        BlockPos bp = hit.getBlockPos().offset(hit.getSide());
        Vec3d ground = Vec3d.ofBottomCenter(bp);
        boolean used = true;
        switch (id) {
            case "veh_f16" -> Vehicles.boardLater(Vehicles.spawnF16(sw, ground.add(0, 1.0, 0), sp.getYaw()), sp);
            case "veh_tank" -> Vehicles.boardLater(Vehicles.spawnGround(sw, ground, sp.getYaw(), GroundVehicle.TANK), sp);
            case "veh_btr" -> Vehicles.boardLater(Vehicles.spawnGround(sw, ground, sp.getYaw(), GroundVehicle.BTR), sp);
            case "pvo" -> AirDefense.add(sw, ground);
            default -> used = strike(sw, sp, id, hit.getPos());
        }
        if (used && !sp.isCreative()) st.decrement(1);
        return ActionResult.SUCCESS;
    }

    private static ActionResult onUseItem(PlayerEntity player, World world, Hand hand) {
        if (world.isClient || !(player instanceof ServerPlayerEntity sp) || !(world instanceof ServerWorld sw)) return ActionResult.PASS;
        ItemStack st = sp.getStackInHand(hand);
        String id = idOf(st);
        if (id == null || !id.startsWith("s_")) return ActionResult.PASS;
        if (!allowed(sp)) return ActionResult.PASS;

        if (pilotedKind(id) != null) {
            if (strike(sw, sp, id, sp.getPos()) && !sp.isCreative()) st.decrement(1);
            return ActionResult.SUCCESS;
        }
        HitResult hit = sp.raycast(400.0, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            sp.sendMessage(Text.literal("Смотри на блок (дальше 400 блоков или небо)"), true);
            return ActionResult.SUCCESS;
        }
        if (strike(sw, sp, id, hit.getPos()) && !sp.isCreative()) st.decrement(1);
        return ActionResult.SUCCESS;
    }

    private static PilotedMissile.Kind pilotedKind(String id) {
        return switch (id) {
            case "s_cruise" -> PilotedMissile.Kind.CRUISE;
            case "s_ballistic" -> PilotedMissile.Kind.BALLISTIC;
            case "s_himars" -> PilotedMissile.Kind.HIMARS;
            case "s_fpv" -> PilotedMissile.Kind.FPV;
            case "s_shahed" -> PilotedMissile.Kind.SHAHED;
            default -> null;
        };
    }

    private static boolean strike(ServerWorld w, ServerPlayerEntity p, String id, Vec3d target) {
        PilotedMissile.Kind pk = pilotedKind(id);
        if (pk != null) {                       // you sit in it and fly it yourself
            PilotedMissile.launch(w, pk, p);
            return true;
        }
        StrikeType type = "s_f16".equals(id) ? StrikeType.F16 : null;
        if (type == null) return false;
        if (!w.isChunkLoaded(BlockPos.ofFloored(target))) {
            p.sendMessage(Text.literal("Цель в незагруженном чанке"), true);
            return false;
        }
        String msg = Strikes.launch(w, type, target);
        p.sendMessage(Text.literal(msg), true);
        return true;
    }
}
