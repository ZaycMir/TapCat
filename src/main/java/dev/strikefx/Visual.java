package dev.strikefx;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** A group of vanilla block-display entities that move together (one model). */
public final class Visual {
    public static final String TAG = "strikefx";
    static final Set<Object> LIVE = Collections.newSetFromMap(new IdentityHashMap<>());

    private final List<DisplayEntity.BlockDisplayEntity> ents = new ArrayList<>();

    public Visual(ServerWorld world, Part[] parts, Vec3d pos, float yaw, float pitch) {
        for (Part p : parts) {
            try {
                DisplayEntity.BlockDisplayEntity e = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
                e.readNbt(nbt(p));
                e.addCommandTag(TAG);
                e.setPosition(pos.x, pos.y, pos.z);
                e.setYaw(yaw);
                e.setPitch(pitch);
                if (world.spawnEntity(e)) {
                    ents.add(e);
                    LIVE.add(e);
                }
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.warn("Could not spawn display part", t);
            }
        }
    }

    private static NbtList floats(float... v) {
        NbtList l = new NbtList();
        for (float f : v) l.add(NbtFloat.of(f));
        return l;
    }

    private static NbtCompound nbt(Part p) {
        double a = Math.toRadians(p.yaw());
        float hx = p.sx() / 2f, hy = p.sy() / 2f, hz = p.sz() / 2f;
        float cx = (float) (hx * Math.cos(a) + hz * Math.sin(a));
        float cz = (float) (-hx * Math.sin(a) + hz * Math.cos(a));

        NbtCompound n = new NbtCompound();
        NbtCompound state = new NbtCompound();
        state.putString("Name", p.block());
        n.put("block_state", state);

        NbtCompound tr = new NbtCompound();
        tr.put("translation", floats(p.x() - cx, p.y() - hy, p.z() - cz));
        tr.put("scale", floats(p.sx(), p.sy(), p.sz()));
        tr.put("left_rotation", floats(0f, (float) Math.sin(a / 2), 0f, (float) Math.cos(a / 2)));
        tr.put("right_rotation", floats(0f, 0f, 0f, 1f));
        n.put("transformation", tr);

        n.putInt("teleport_duration", 2);
        n.putFloat("view_range", 6.0f);
        NbtCompound br = new NbtCompound();
        br.putInt("block", 15);
        br.putInt("sky", 15);
        n.put("brightness", br);
        return n;
    }

    public void move(Vec3d p, float yaw, float pitch) {
        for (DisplayEntity.BlockDisplayEntity e : ents) {
            e.setPosition(p.x, p.y, p.z);
            e.setYaw(yaw);
            e.setPitch(pitch);
        }
    }

    /** false when the entities were never spawned or their chunk got unloaded */
    public boolean valid() {
        if (ents.isEmpty()) return false;
        for (DisplayEntity.BlockDisplayEntity e : ents) if (e.isRemoved()) return false;
        return true;
    }

    public void remove() {
        for (DisplayEntity.BlockDisplayEntity e : ents) {
            e.discard();
            LIVE.remove(e);
        }
        ents.clear();
    }
}
