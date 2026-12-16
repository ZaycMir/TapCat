package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Base class of every kill effect. Time is tracked in seconds. */
public abstract class KillEffect {
    protected final Vec3d target;
    protected final Vec3d viewer;
    protected final Random rng = new Random();
    protected float t;
    private final List<FollowSound> loops = new ArrayList<>();

    protected KillEffect(Vec3d target, Vec3d viewer) {
        this.target = target;
        this.viewer = viewer;
    }

    /** @return false when the effect is completely finished */
    public abstract boolean update(float dt, ClientWorld world, MinecraftClient mc);

    public abstract void render(MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, ClientWorld world, float partial);

    /** solid boxes (world space) the local player must not walk through */
    public void colliders(List<Box> out) {}

    /** true for one frame in every 1/20 s: particle trails must not depend on the frame rate */
    protected boolean pTick;
    private float pAcc;

    public final void stepParticles(float dt) {
        pAcc += dt;
        pTick = pAcc >= 0.05f;
        if (pTick) pAcc = Math.min(pAcc - 0.05f, 0.05f);
    }

    protected FollowSound loop(FollowSound s) {
        loops.add(s);
        MinecraftClient.getInstance().getSoundManager().play(s);
        return s;
    }

    public void stopSounds() {
        for (FollowSound s : loops) s.stop();
        loops.clear();
    }

    protected static double dist(MinecraftClient mc, Vec3d p) {
        return mc.gameRenderer.getCamera().getPos().distanceTo(p);
    }
}
