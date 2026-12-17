package dev.strikefx;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Base of every rideable vehicle. Visual = block displays, seat = invisible marker armour stand,
 * hit box (to click and board) = interaction entity. Everything is vanilla, so no client mod is needed.
 */
public abstract class Vehicle {
    protected final ServerWorld world;
    public Vec3d pos;
    public float yaw, pitch;
    public boolean dead;
    protected Visual vis;
    protected ArmorStandEntity seat;
    protected InteractionEntity hitbox;
    protected ServerPlayerEntity pilot;

    protected Vehicle(ServerWorld world, Vec3d pos, float yaw) {
        this.world = world;
        this.pos = pos;
        this.yaw = yaw;
    }

    protected abstract Part[] model();
    /** pilot feet, local: x = right, y = up, z = forward */
    protected abstract Vec3d seatOffset();
    protected abstract float hitWidth();
    protected abstract float hitHeight();
    public abstract String name();
    public abstract void tick();

    public ServerWorld world() { return world; }
    public ServerPlayerEntity pilot() { return pilot; }

    // ------------------------------------------------------------------ geometry

    protected Vec3d forward() {
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        return new Vec3d(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
    }

    protected Vec3d rightVec() {
        double yr = Math.toRadians(yaw);
        return new Vec3d(-Math.cos(yr), 0, -Math.sin(yr));
    }

    protected Vec3d upVec() {
        return rightVec().crossProduct(forward()).normalize();
    }

    /** local (right, up, forward) to world position */
    protected Vec3d toWorld(double side, double up, double fwd) {
        return pos.add(rightVec().multiply(side)).add(upVec().multiply(up)).add(forward().multiply(fwd));
    }

    // ------------------------------------------------------------------ entities

    public void spawn() {
        try {
            seat = new ArmorStandEntity(EntityType.ARMOR_STAND, world);
            NbtCompound n = new NbtCompound();
            n.putBoolean("Marker", true);
            n.putBoolean("Invisible", true);
            n.putBoolean("NoGravity", true);
            seat.readNbt(n);
            seat.addCommandTag(Visual.TAG);
            seat.setInvulnerable(true);
            Vec3d sp = seatWorld();
            seat.setPosition(sp.x, sp.y, sp.z);
            if (world.spawnEntity(seat)) Visual.LIVE.add(seat);

            hitbox = new InteractionEntity(EntityType.INTERACTION, world);
            NbtCompound h = new NbtCompound();
            h.putFloat("width", hitWidth());
            h.putFloat("height", hitHeight());
            h.putBoolean("response", true);
            hitbox.readNbt(h);
            hitbox.addCommandTag(Visual.TAG);
            hitbox.setPosition(pos.x, hitboxBaseY(), pos.z);
            if (world.spawnEntity(hitbox)) Visual.LIVE.add(hitbox);
        } catch (Throwable t) {
            StrikeFxMod.LOGGER.error("Could not create vehicle entities", t);
        }
        syncVisual();
    }

    protected Vec3d seatWorld() {
        Vec3d o = seatOffset();
        return toWorld(o.x, o.y, o.z);
    }

    public boolean owns(Entity e) {
        return e == hitbox || e == seat;
    }

    /** move everything to the current pos / yaw / pitch */
    protected void syncVisual() {
        BlockPos bp = BlockPos.ofFloored(pos);
        if (world.isChunkLoaded(bp)) {
            if (vis == null || !vis.valid()) {
                if (vis != null) vis.remove();
                vis = new Visual(world, model(), pos, yaw, pitch);
            } else {
                vis.move(pos, yaw, pitch);
            }
        }
        if (seat != null && !seat.isRemoved()) {
            Vec3d sp = seatWorld();
            seat.setPosition(sp.x, sp.y, sp.z);
        }
        if (hitbox != null && !hitbox.isRemoved()) {
            hitbox.setPosition(pos.x, hitboxBaseY(), pos.z);
        }
    }

    protected double hitboxBaseY() {
        return pos.y - hitHeight() / 2.0;
    }

    // ------------------------------------------------------------------ pilot

    public boolean board(ServerPlayerEntity p) {
        if (dead) return false;
        if (pilot != null && !pilot.isRemoved() && pilot != p) {
            p.sendMessage(Text.literal("Место занято"), true);
            return false;
        }
        if (seat == null || seat.isRemoved()) return false;
        if (p.startRiding(seat, true)) {
            pilot = p;
            p.sendMessage(Text.literal(controlsHint()), false);
            return true;
        }
        return false;
    }

    protected abstract String controlsHint();

    /** pilot got out (Shift) or disconnected */
    protected void refreshPilot() {
        if (pilot != null && (pilot.isRemoved() || pilot.getVehicle() != seat)) pilot = null;
    }

    public void remove() {
        dead = true;
        if (pilot != null) {
            pilot.stopRiding();
            pilot = null;
        }
        if (vis != null) vis.remove();
        vis = null;
        if (seat != null) {
            seat.discard();
            Visual.LIVE.remove(seat);
        }
        if (hitbox != null) {
            hitbox.discard();
            Visual.LIVE.remove(hitbox);
        }
    }

    // ------------------------------------------------------------------ collision helper

    /** 0 = free, 1 = solid block, 2 = chunk not loaded */
    protected static int probe(ServerWorld w, Vec3d p) {
        BlockPos bp = BlockPos.ofFloored(p);
        if (!w.isChunkLoaded(bp)) return 2;
        return w.getBlockState(bp).getCollisionShape(w, bp).isEmpty() ? 0 : 1;
    }
}
