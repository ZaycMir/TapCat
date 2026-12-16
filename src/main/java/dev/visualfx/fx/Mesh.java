package dev.visualfx.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;

/**
 * Tiny procedural model builder. Everything is drawn with one white, slightly grainy texture and
 * tinted with vertex colours, so no model / texture files are needed.
 */
public final class Mesh {
    public static final Identifier TEX = Identifier.of("visualfx", "textures/fx.png");
    public static final int FULL_BRIGHT = 0xF000F0;

    public final MatrixStack ms;
    public int light;
    /** draw into the translucent layer with {@link #alpha} */
    public boolean glass;
    public int alpha = 255;

    private final VertexConsumerProvider vcp;

    public Mesh(MatrixStack ms, VertexConsumerProvider vcp, int light) {
        this.ms = ms;
        this.vcp = vcp;
        this.light = light;
    }

    /**
     * Always ask the provider again: switching between the solid and the translucent layer (or any
     * other getBuffer call, e.g. text / vanilla entity rendering) ends the previous builder, so a
     * cached one would throw "Not building!".
     */
    private VertexConsumer vc() {
        return vcp.getBuffer(glass ? RenderLayer.getEntityTranslucent(TEX) : RenderLayer.getEntityCutoutNoCull(TEX));
    }

    // ------------------------------------------------------------------ transforms

    public void push() { ms.push(); }
    public void pop() { ms.pop(); }
    public void move(float x, float y, float z) { ms.translate(x, y, z); }
    public void scale(float x, float y, float z) { ms.scale(x, y, z); }
    public void rotX(float deg) { ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(deg)); }
    public void rotY(float deg) { ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(deg)); }
    public void rotZ(float deg) { ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(deg)); }
    public void rotate(Quaternionf q) { ms.multiply(q); }

    /** run a block with full-bright (emissive) lighting */
    public int pushEmissive() { int old = light; light = FULL_BRIGHT; return old; }
    public void popEmissive(int old) { light = old; }

    // ------------------------------------------------------------------ primitives

    private void quad(int rgb, float nx, float ny, float nz,
                      float ax, float ay, float az, float bx, float by, float bz,
                      float cx, float cy, float cz, float dx, float dy, float dz) {
        VertexConsumer c = vc();
        MatrixStack.Entry e = ms.peek();
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        c.vertex(e, ax, ay, az).color(r, g, b, alpha).texture(0f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
        c.vertex(e, bx, by, bz).color(r, g, b, alpha).texture(1f, 0f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
        c.vertex(e, cx, cy, cz).color(r, g, b, alpha).texture(1f, 1f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
        c.vertex(e, dx, dy, dz).color(r, g, b, alpha).texture(0f, 1f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
    }

    private void tri(int rgb, float nx, float ny, float nz,
                     float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz) {
        quad(rgb, nx, ny, nz, ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz);
    }

    /** axis aligned box */
    public void box(float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {
        quad(rgb, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        quad(rgb, -1, 0, 0, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
        quad(rgb, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(rgb, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
        quad(rgb, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(rgb, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
    }

    /** box given by centre and half sizes */
    public void cbox(float cx, float cy, float cz, float hx, float hy, float hz, int rgb) {
        box(cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz, rgb);
    }

    /** cone / cylinder / ellipse loft along +Z, no caps */
    public void loft(float z0, float rx0, float ry0, float z1, float rx1, float ry1, int sides, int rgb) {
        float dz = z1 - z0;
        float dr = ((rx1 + ry1) - (rx0 + ry0)) * 0.5f;
        for (int i = 0; i < sides; i++) {
            double a0 = 2 * Math.PI * i / sides, a1 = 2 * Math.PI * (i + 1) / sides, am = (a0 + a1) * 0.5;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos(am), ny = (float) Math.sin(am);
            float nz = dz == 0 ? 0 : -dr / dz;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            quad(rgb, nx / len, ny / len, nz / len,
                    c0 * rx0, s0 * ry0, z0, c1 * rx0, s1 * ry0, z0,
                    c1 * rx1, s1 * ry1, z1, c0 * rx1, s0 * ry1, z1);
        }
    }

    public void loft(float z0, float r0, float z1, float r1, int sides, int rgb) {
        loft(z0, r0, r0, z1, r1, r1, sides, rgb);
    }

    /** flat disc facing +Z (nz = 1) or -Z (nz = -1) */
    public void cap(float z, float rx, float ry, int sides, int rgb, float nz) {
        for (int i = 0; i < sides; i++) {
            double a0 = 2 * Math.PI * i / sides, a1 = 2 * Math.PI * (i + 1) / sides;
            tri(rgb, 0, 0, nz, 0, 0, z,
                    (float) Math.cos(a0) * rx, (float) Math.sin(a0) * ry, z,
                    (float) Math.cos(a1) * rx, (float) Math.sin(a1) * ry, z);
        }
    }

    /** closed cylinder along +Z */
    public void cylinder(float z0, float z1, float r, int sides, int rgb) {
        loft(z0, r, z1, r, sides, rgb);
        cap(z0, r, r, sides, rgb, -1);
        cap(z1, r, r, sides, rgb, 1);
    }

    /** wheel whose axle runs along Z (vehicle width), spinning about Z */
    public void wheelZ(float cx, float cy, float cz, float radius, float halfWidth, float spinDeg, int sides, int tire, int rim) {
        push();
        move(cx, cy, cz);
        rotZ(spinDeg);
        cylinder(-halfWidth, halfWidth, radius, sides, tire);
        cap(-halfWidth - 0.002f, radius * 0.6f, radius * 0.6f, sides, rim, -1);
        cap(halfWidth + 0.002f, radius * 0.6f, radius * 0.6f, sides, rim, 1);
        // lug nuts so the rotation is visible
        for (int i = 0; i < 5; i++) {
            float a = (float) (2 * Math.PI * i / 5);
            float px = (float) Math.cos(a) * radius * 0.32f, py = (float) Math.sin(a) * radius * 0.32f;
            box(px - 0.03f, py - 0.03f, halfWidth + 0.002f, px + 0.03f, py + 0.03f, halfWidth + 0.03f, 0x55585c);
            box(px - 0.03f, py - 0.03f, -halfWidth - 0.03f, px + 0.03f, py + 0.03f, -halfWidth - 0.002f, 0x55585c);
        }
        pop();
    }

    /** extruded convex polygon in the XZ plane (pts = x,z pairs), thickness from y0 to y1 */
    public void slab(float[] xz, float y0, float y1, int rgb) {
        int n = xz.length / 2;
        for (int i = 1; i < n - 1; i++) {
            tri(rgb, 0, 1, 0, xz[0], y1, xz[1], xz[2 * i], y1, xz[2 * i + 1], xz[2 * i + 2], y1, xz[2 * i + 3]);
            tri(rgb, 0, -1, 0, xz[0], y0, xz[1], xz[2 * i], y0, xz[2 * i + 1], xz[2 * i + 2], y0, xz[2 * i + 3]);
        }
        float cx = 0, cz = 0;
        for (int i = 0; i < n; i++) { cx += xz[2 * i]; cz += xz[2 * i + 1]; }
        cx /= n; cz /= n;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float x1 = xz[2 * i], z1 = xz[2 * i + 1], x2 = xz[2 * j], z2 = xz[2 * j + 1];
            float nx = z2 - z1, nz = -(x2 - x1);
            float mx = (x1 + x2) / 2 - cx, mz = (z1 + z2) / 2 - cz;
            if (nx * mx + nz * mz < 0) { nx = -nx; nz = -nz; }
            float len = (float) Math.sqrt(nx * nx + nz * nz);
            if (len < 1e-6f) continue;
            quad(rgb, nx / len, 0, nz / len, x1, y0, z1, x2, y0, z2, x2, y1, z2, x1, y1, z1);
        }
    }

    /** flat ring on the XZ plane (used for ground markers) */
    public void ring(float r0, float r1, int sides, float y, int rgb) {
        for (int i = 0; i < sides; i++) {
            double a0 = 2 * Math.PI * i / sides, a1 = 2 * Math.PI * (i + 1) / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            quad(rgb, 0, 1, 0, c0 * r0, y, s0 * r0, c1 * r0, y, s1 * r0, c1 * r1, y, s1 * r1, c0 * r1, y, s0 * r1);
        }
    }

    /** thin beam between two points in the current space (laser, tracer) */
    public void beam(float x0, float y0, float z0, float x1, float y1, float z1, float thickness, int rgb) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) return;
        push();
        move(x0, y0, z0);
        Quaternionf q = new Quaternionf().rotationTo(0f, 0f, 1f, dx / len, dy / len, dz / len);
        rotate(q);
        float h = thickness * 0.5f;
        box(-h, -h, 0, h, h, len, rgb);
        pop();
    }

    /** world-space text laid on the XY plane facing +Z (reads left to right when viewed from +Z) */
    public void text(String s, float heightBlocks, int argb) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        float sc = heightBlocks / 8f;
        ms.push();
        ms.scale(sc, -sc, sc);
        float w = tr.getWidth(s);
        tr.draw(s, -w / 2f, -4f, argb, false, ms.peek().getPositionMatrix(), vcp,
                TextRenderer.TextLayerType.POLYGON_OFFSET, 0, light);
        ms.pop();
    }

    /** make sure everything is submitted before the caller pops its matrices */
    public void finish() {
        // nothing to do: the owner of the provider draws it once per frame
    }
}
