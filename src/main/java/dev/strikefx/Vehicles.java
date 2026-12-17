package dev.strikefx;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Vehicles {
    private Vehicles() {}

    private static final List<Vehicle> LIST = new ArrayList<>();

    public static F16Vehicle spawnF16(ServerWorld w, Vec3d pos, float yaw) {
        F16Vehicle v = new F16Vehicle(w, pos, yaw);
        v.spawn();
        LIST.add(v);
        return v;
    }

    public static GroundVehicle spawnGround(ServerWorld w, Vec3d pos, float yaw, GroundVehicle.Spec spec) {
        GroundVehicle v = new GroundVehicle(w, pos, yaw, spec);
        v.spawn();
        LIST.add(v);
        return v;
    }

    /** put the player into the seat a moment after the vehicle exists (entities need a tick to be tracked) */
    public static void boardLater(Vehicle v, ServerPlayerEntity sp) {
        if (sp == null) return;
        Tasks.later(3, () -> {
            if (!v.dead && !sp.isRemoved()) v.board(sp);
        });
    }

    public static void tick() {
        Iterator<Vehicle> it = LIST.iterator();
        while (it.hasNext()) {
            Vehicle v = it.next();
            try {
                v.tick();
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.error("Vehicle failed, removing it", t);
                v.remove();
            }
            if (v.dead) it.remove();
        }
    }

    public static void clear() {
        for (Vehicle v : LIST) v.remove();
        LIST.clear();
    }

    public static int count() { return LIST.size(); }

    public static Vehicle nearest(ServerWorld w, Vec3d p, double range) {
        Vehicle best = null;
        double bd = range;
        for (Vehicle v : LIST) {
            if (v.world() != w || v.dead) continue;
            double d = v.pos.distanceTo(p);
            if (d <= bd) {
                bd = d;
                best = v;
            }
        }
        return best;
    }

    public static List<String> describe() {
        List<String> out = new ArrayList<>();
        for (Vehicle v : LIST) {
            out.add(String.format("%s  %.0f %.0f %.0f%s", v.name(), v.pos.x, v.pos.y, v.pos.z,
                    v.pilot() != null ? "  (пилот: " + v.pilot().getName().getString() + ")" : ""));
        }
        return out;
    }

    /** right click on the hit box = board */
    public static ActionResult onUse(PlayerEntity player, World world, Hand hand, Entity entity, EntityHitResult hit) {
        if (world.isClient || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
        for (Vehicle v : LIST) {
            if (v.owns(entity)) {
                v.board(sp);
                return ActionResult.SUCCESS;
            }
        }
        return ActionResult.PASS;
    }
}
