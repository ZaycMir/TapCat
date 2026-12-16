package dev.visualfx.fx;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Small math / lighting helpers shared by all effects. */
public final class Fx {
    private Fx() {}

    public static float c01(float x) { return x < 0f ? 0f : Math.min(x, 1f); }

    /** progress of t inside [a,b] as 0..1 */
    public static float seg(float t, float a, float b) { return c01((t - a) / (b - a)); }

    public static float smooth(float x) { x = c01(x); return x * x * (3f - 2f * x); }

    public static float outQuad(float x) { x = c01(x); return 1f - (1f - x) * (1f - x); }

    public static float inQuad(float x) { x = c01(x); return x * x; }

    public static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    public static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    public static float lerpAngle(float a, float b, float t) {
        float d = (float) (((b - a) % (2 * Math.PI) + 3 * Math.PI) % (2 * Math.PI) - Math.PI);
        return a + d * t;
    }

    public static Vec3d hermite(Vec3d p0, Vec3d m0, Vec3d p1, Vec3d m1, double s) {
        double s2 = s * s, s3 = s2 * s;
        double h00 = 2 * s3 - 3 * s2 + 1, h10 = s3 - 2 * s2 + s, h01 = -2 * s3 + 3 * s2, h11 = s3 - s2;
        return p0.multiply(h00).add(m0.multiply(h10)).add(p1.multiply(h01)).add(m1.multiply(h11));
    }

    /** yaw (radians) so that model +Z points along the horizontal part of v */
    public static float yawOf(Vec3d v) { return (float) Math.atan2(v.x, v.z); }

    /** pitch (radians, positive = nose up) of v */
    public static float pitchOf(Vec3d v) {
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        return (float) Math.atan2(v.y, h);
    }

    public static Vec3d horiz(double angleRad) { return new Vec3d(Math.cos(angleRad), 0, Math.sin(angleRad)); }

    /** packed lightmap with a floor so effects never go fully black in unloaded chunks */
    public static int light(ClientWorld w, double x, double y, double z) {
        int l = WorldRenderer.getLightmapCoordinates(w, BlockPos.ofFloored(x, y, z));
        int sky = LightmapTextureManager.getSkyLightCoordinates(l);
        int blk = LightmapTextureManager.getBlockLightCoordinates(l);
        return LightmapTextureManager.pack(Math.max(blk, 2), Math.max(sky, 11));
    }

    public static int sky() { return LightmapTextureManager.pack(0, 15); }
}
