package dev.strikefx;

import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Anything that flies: missiles, drones, planes, interceptors. */
public abstract class Shot {
    protected final ServerWorld world;
    public Vec3d pos = Vec3d.ZERO;
    public Vec3d vel = Vec3d.ZERO;
    protected Vec3d dir = new Vec3d(0, -1, 0);
    public boolean dead;
    /** can be shot down by air defence */
    public boolean hostile;
    public double interceptChance;
    public int targetedBy;
    protected int age;
    protected Visual vis;

    protected Shot(ServerWorld world) {
        this.world = world;
    }

    public ServerWorld world() { return world; }

    public abstract void tick();

    /** called when air defence destroys it */
    public void shotDown() {
        kill();
    }

    public void kill() {
        dead = true;
        if (vis != null) {
            vis.remove();
            vis = null;
        }
    }

    /** spawn / move the model; the display entities only exist where the chunk is loaded */
    protected void show(Part[] model, Vec3d d) {
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        double sy = Math.max(-1.0, Math.min(1.0, d.y));
        float pitch = (float) Math.toDegrees(-Math.asin(sy));
        BlockPos bp = BlockPos.ofFloored(pos);
        if (!world.isChunkLoaded(bp)) {
            if (vis != null) {
                vis.remove();
                vis = null;
            }
            return;
        }
        if (vis != null && !vis.valid()) {
            vis.remove();
            vis = null;
        }
        if (vis == null) vis = new Visual(world, model, pos, yaw, pitch);
        else vis.move(pos, yaw, pitch);
    }

    protected boolean hitsTerrain() {
        return solidAt(pos);
    }

    protected boolean solidAt(Vec3d p) {
        BlockPos bp = BlockPos.ofFloored(p);
        if (!world.isChunkLoaded(bp)) return false;
        BlockState st = world.getBlockState(bp);
        return !st.getCollisionShape(world, bp).isEmpty();
    }
}
