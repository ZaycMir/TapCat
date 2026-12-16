package dev.visualfx;

import dev.visualfx.fx.EffectType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Settings screen. Page Up / Esc closes it. */
public class VfxMenuScreen extends Screen {
    private static final int BG = 0xEE0B0D14;
    private static final int BORDER = 0xFF262B3A;
    private static final int CARD = 0xFF151925;
    private static final int ACCENT = 0xFF8B7BFF;
    private static final int ACCENT2 = 0xFF2DE0B0;
    private static final int TEXT = 0xFFEDEFF5;
    private static final int MUTED = 0xFF8D93A6;
    private static final int OFF = 0xFF353B4B;
    private static final int TRACK = 0xFF262B3A;

    private interface Widget {
        void render(DrawContext c, int mx, int my, float dt);
        boolean click(double mx, double my, int button);
    }

    private final List<Widget> widgets = new ArrayList<>();
    private Slider active;
    private long lastNanos = System.nanoTime();

    private int px, py, pw, ph;
    private int c1x, c2x, cw, cardTop, cardBottom;

    public VfxMenuScreen() {
        super(Text.literal("VisualFX"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        widgets.clear();
        active = null;

        pw = Math.min(width - 16, 560);
        int gap = 10;
        cw = (pw - gap) / 2;
        px = (width - pw) / 2;
        ph = 188;
        py = Math.max(6, (height - ph) / 2);
        c1x = px;
        c2x = px + cw + gap;
        cardTop = py + 30;
        cardBottom = py + ph;

        // ---- card 1: kill effect ----
        int ix = c1x + 10, iw = cw - 20, y = cardTop + 20;
        widgets.add(new Toggle("Эффект при убийстве", "включить кил-эффект",
                VisualFxConfig::killEffect, v -> { VisualFxConfig.setKillEffect(v); VisualFxConfig.save(); }, ix, y, iw));
        y += 32;
        widgets.add(new Cycle(ix, y, iw));
        y += 28;
        widgets.add(new Slider("Громкость эффекта", 0.1f, 1.5f,
                VisualFxConfig::effectVolume, v -> { VisualFxConfig.setEffectVolume(v); },
                v -> Math.round(v * 100) + "%", ix, y, iw));
        y += 30;
        widgets.add(new Button("Показать эффект", ix, y, iw, 20,
                () -> VfxCommands.testStrike(client)));

        // ---- card 2: hands (edited directly on the hands, see handleHover / mouse methods) ----
        ix = c2x + 10; iw = cw - 20;
        widgets.add(new Button("Сбросить руки", ix, cardTop + 92, iw, 20, VisualFxConfig::resetViewmodel));
    }

    // ------------------------------------------------------------------ drawing helpers

    private static void rrect(DrawContext c, int x, int y, int w, int h, int color) {
        c.fill(x + 2, y, x + w - 2, y + h, color);
        c.fill(x, y + 2, x + w, y + h - 2, color);
        c.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
    }

    private static int lerpColor(int a, int b, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int aa = (int) MathHelper.lerp(t, (a >>> 24) & 255, (b >>> 24) & 255);
        int ar = (int) MathHelper.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int ag = (int) MathHelper.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int ab = (int) MathHelper.lerp(t, a & 255, b & 255);
        return (aa << 24) | (ar << 16) | (ag << 8) | ab;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x30000000);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        long now = System.nanoTime();
        float dt = Math.min((now - lastNanos) / 1.0e9f, 0.1f);
        lastNanos = now;

        // header
        rrect(ctx, px, py, pw, ph, BORDER);
        rrect(ctx, px + 1, py + 1, pw - 2, ph - 2, BG);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(px + 12, py + 9, 0);
        ctx.getMatrices().scale(1.5f, 1.5f, 1f);
        ctx.drawText(textRenderer, "VISUAL FX", 0, 0, ACCENT2, false);
        ctx.getMatrices().pop();
        String hint = "Page Up — закрыть";
        ctx.drawText(textRenderer, hint, px + pw - 12 - textRenderer.getWidth(hint), py + 12, MUTED, false);

        // cards
        card(ctx, c1x + 4, cardTop, cw - 8, cardBottom - cardTop - 4, "КИЛ-ЭФФЕКТ");
        card(ctx, c2x + 4, cardTop, cw - 8, cardBottom - cardTop - 4, "РУКИ");

        for (Widget w : widgets) w.render(ctx, mouseX, mouseY, dt);

        String[] hints = {"Наведи курсор на руку —", "появится рамка.", "Тяни рамку: сдвиг по X.", "Тяни за угол или колесо: размер."};
        for (int i = 0; i < hints.length; i++) {
            ctx.drawText(textRenderer, hints[i], c2x + 14, cardTop + 22 + i * 13, i < 2 ? TEXT : MUTED, false);
        }

        for (int k = 0; k < 2; k++) {
            boolean right = k == 0;
            boolean show = dragMode != 0 ? dragRight == right : hoverHand(mouseX, mouseY) == (right ? 1 : 2);
            if (show) drawHandFrame(ctx, right);
        }
    }

    // ------------------------------------------------------------------ hand editor

    private int dragMode;          // 0 none, 1 move, 2 resize
    private boolean dragRight;

    private static final float EXT_IN = 0.36f, EXT_OUT = 0.20f, EXT_UP = 0.76f;

    private float anchorX(boolean right) {
        return width / 2f + (right ? 1f : -1f) * 0.55f * height + VisualFxConfig.offsetX(right) * height;
    }

    private float anchorY() { return height * 1.01f; }

    /** x0, y0, x1, y1 of the hand frame in GUI coordinates */
    private float[] handRect(boolean right) {
        float sc = VisualFxConfig.scale(right), ax = anchorX(right), ay = anchorY();
        float inner = ax + (right ? -1f : 1f) * EXT_IN * height * sc;
        float outer = ax + (right ? 1f : -1f) * EXT_OUT * height * sc;
        return new float[]{Math.min(inner, outer), ay - EXT_UP * height * sc, Math.max(inner, outer), Math.min(ay, height - 1f)};
    }

    private boolean inPanel(double mx, double my) {
        return inside(mx, my, px, py, pw, ph);
    }

    /** @return 1 right hand, 2 left hand, 0 none */
    private int hoverHand(double mx, double my) {
        if (inPanel(mx, my)) return 0;
        for (int k = 0; k < 2; k++) {
            float[] r = handRect(k == 0);
            if (mx >= r[0] && mx <= r[2] && my >= r[1] && my <= r[3]) return k + 1;
        }
        return 0;
    }

    private float[] handle(boolean right) {
        float[] r = handRect(right);
        float hx = right ? r[0] : r[2];
        return new float[]{hx, r[1]};
    }

    private boolean onHandle(boolean right, double mx, double my) {
        float[] h = handle(right);
        return Math.abs(mx - h[0]) <= 7 && Math.abs(my - h[1]) <= 7;
    }

    private void drawHandFrame(DrawContext c, boolean right) {
        float[] r = handRect(right);
        int x0 = Math.round(r[0]), y0 = Math.round(Math.max(r[1], 2)), x1 = Math.round(r[2]), y1 = Math.round(r[3]);
        c.fill(x0, y0, x1, y0 + 1, ACCENT2);
        c.fill(x0, y1 - 1, x1, y1, ACCENT2);
        c.fill(x0, y0, x0 + 1, y1, ACCENT2);
        c.fill(x1 - 1, y0, x1, y1, ACCENT2);
        float[] h = handle(right);
        c.fill(Math.round(h[0]) - 4, Math.round(Math.max(h[1], 4)) - 4, Math.round(h[0]) + 4, Math.round(Math.max(h[1], 4)) + 4, ACCENT);
        String label = (right ? "Правая рука" : "Левая рука") + "  x" + String.format("%.2f", VisualFxConfig.scale(right))
                + "  сдвиг " + String.format("%+.2f", VisualFxConfig.offsetX(right));
        int tw = textRenderer.getWidth(label);
        int lx = Math.max(2, Math.min(width - tw - 6, x0 + 4));
        int ly = Math.max(14, y0 + 6);
        c.fill(lx - 3, ly - 3, lx + tw + 3, ly + 11, 0xCC0B0D14);
        c.drawText(textRenderer, label, lx, ly, TEXT, false);
    }

    private void card(DrawContext c, int x, int y, int w, int h, String title) {
        rrect(c, x, y, w, h, CARD);
        c.fill(x + 8, y + 15, x + w - 8, y + 16, BORDER);
        c.drawText(textRenderer, title, x + 8, y + 5, MUTED, false);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !inPanel(mx, my)) {
            int hov = hoverHand(mx, my);
            for (int k = 0; k < 2; k++) {
                boolean right = k == 0;
                if (onHandle(right, mx, my) || hov == k + 1) {
                    dragRight = right;
                    dragMode = onHandle(right, mx, my) ? 2 : 1;
                    return true;
                }
            }
        }
        for (Widget w : widgets) {
            if (w.click(mx, my, button)) return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragMode == 1) {
            VisualFxConfig.setOffsetX(dragRight, VisualFxConfig.offsetX(dragRight) + (float) (dx / height));
            return true;
        }
        if (dragMode == 2) {
            float ax = anchorX(dragRight);
            float inward = dragRight ? ax - (float) mx : (float) mx - ax;
            float sx = inward / (EXT_IN * height);
            float sy = (anchorY() - (float) my) / (EXT_UP * height);
            VisualFxConfig.setScale(dragRight, (sx + sy) * 0.5f);
            return true;
        }
        if (active != null) {
            active.drag(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragMode != 0) {
            dragMode = 0;
            VisualFxConfig.save();
            return true;
        }
        if (active != null) {
            active = null;
            VisualFxConfig.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmount, double vAmount) {
        int hov = hoverHand(mx, my);
        if (hov != 0) {
            boolean right = hov == 1;
            VisualFxConfig.setScale(right, VisualFxConfig.scale(right) + (float) vAmount * 0.05f);
            VisualFxConfig.save();
            return true;
        }
        return super.mouseScrolled(mx, my, hAmount, vAmount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP || VfxMenu.matches(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean armed;

    /** Fallback: close on a fresh Page Up press even if keyPressed never reaches the screen. */
    @Override
    public void tick() {
        super.tick();
        if (client == null) return;
        long win = client.getWindow().getHandle();
        boolean down = InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_PAGE_UP)
                || InputUtil.isKeyPressed(win, VfxMenu.boundKeyCode());
        if (!down) armed = true;
        else if (armed) close();
    }

    @Override
    public void removed() {
        VisualFxConfig.save();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ widgets

    private final class Toggle implements Widget {
        final String label, sub;
        final Supplier<Boolean> get;
        final Consumer<Boolean> set;
        final int x, y, w;
        float anim = -1f;

        Toggle(String label, String sub, Supplier<Boolean> get, Consumer<Boolean> set, int x, int y, int w) {
            this.label = label; this.sub = sub; this.get = get; this.set = set;
            this.x = x; this.y = y; this.w = w;
        }

        @Override
        public void render(DrawContext c, int mx, int my, float dt) {
            boolean on = get.get();
            if (anim < 0) anim = on ? 1f : 0f;
            anim += ((on ? 1f : 0f) - anim) * Math.min(1f, dt * 14f);
            c.drawText(textRenderer, label, x, y + 2, TEXT, false);
            c.drawText(textRenderer, sub, x, y + 13, MUTED, false);
            int pw2 = 26, ph2 = 12, pxx = x + w - pw2, pyy = y + 4;
            rrect(c, pxx, pyy, pw2, ph2, lerpColor(OFF, ACCENT, anim));
            int kd = ph2 - 4;
            int kx = pxx + 2 + Math.round((pw2 - kd - 4) * anim);
            rrect(c, kx, pyy + 2, kd, kd, TEXT);
        }

        @Override
        public boolean click(double mx, double my, int button) {
            if (button == 0 && inside(mx, my, x, y, w, 26)) {
                set.accept(!get.get());
                return true;
            }
            return false;
        }
    }

    private final class Cycle implements Widget {
        final int x, y, w;

        Cycle(int x, int y, int w) { this.x = x; this.y = y; this.w = w; }

        @Override
        public void render(DrawContext c, int mx, int my, float dt) {
            boolean hover = inside(mx, my, x, y, w, 20);
            rrect(c, x, y, w, 20, hover ? 0xFF2B3245 : 0xFF202637);
            EffectType t = VisualFxConfig.effectType();
            c.drawText(textRenderer, "Эффект", x + 7, y + 6, MUTED, false);
            String v = "‹  " + t.title() + "  ›";
            c.drawText(textRenderer, v, x + w - 7 - textRenderer.getWidth(v), y + 6, ACCENT2, false);
        }

        @Override
        public boolean click(double mx, double my, int button) {
            if (!inside(mx, my, x, y, w, 20)) return false;
            EffectType t = VisualFxConfig.effectType();
            VisualFxConfig.setEffectType(button == 1 || mx < x + w / 2.0 ? t.prev() : t.next());
            VisualFxConfig.save();
            return true;
        }
    }

    private final class Slider implements Widget {
        final String label;
        final float min, max;
        final Supplier<Float> get;
        final Consumer<Float> set;
        final Function<Float, String> fmt;
        final int x, y, w;

        Slider(String label, float min, float max, Supplier<Float> get, Consumer<Float> set,
               Function<Float, String> fmt, int x, int y, int w) {
            this.label = label; this.min = min; this.max = max; this.get = get; this.set = set;
            this.fmt = fmt; this.x = x; this.y = y; this.w = w;
        }

        @Override
        public void render(DrawContext c, int mx, int my, float dt) {
            float v = get.get();
            c.drawText(textRenderer, label, x, y, TEXT, false);
            String s = fmt.apply(v);
            c.drawText(textRenderer, s, x + w - textRenderer.getWidth(s), y, ACCENT2, false);
            float t = MathHelper.clamp((v - min) / (max - min), 0f, 1f);
            int ty = y + 13;
            rrect(c, x, ty, w, 5, TRACK);
            int fw = Math.round(w * t);
            if (fw > 1) rrect(c, x, ty, fw, 5, ACCENT);
            int kx = x + Math.round((w - 8) * t);
            rrect(c, kx, ty - 2, 8, 9, active == this ? ACCENT2 : TEXT);
        }

        boolean hit(double mx, double my) {
            return inside(mx, my, x - 3, y - 1, w + 6, 24);
        }

        void drag(double mx) {
            double t = MathHelper.clamp((mx - x) / (double) w, 0.0, 1.0);
            float v = (float) (min + (max - min) * t);
            // snap gently to the neutral value
            float neutral = min < 0 ? 0f : 1f;
            if (Math.abs(v - neutral) < (max - min) * 0.012f) v = neutral;
            set.accept(v);
        }

        @Override
        public boolean click(double mx, double my, int button) {
            if (button == 0 && hit(mx, my)) {
                active = this;
                drag(mx);
                return true;
            }
            return false;
        }
    }

    private final class Button implements Widget {
        final String label;
        final int x, y, w, h;
        final Runnable action;

        Button(String label, int x, int y, int w, int h, Runnable action) {
            this.label = label; this.x = x; this.y = y; this.w = w; this.h = h; this.action = action;
        }

        @Override
        public void render(DrawContext c, int mx, int my, float dt) {
            boolean hover = inside(mx, my, x, y, w, h);
            rrect(c, x, y, w, h, hover ? 0xFF9A8CFF : ACCENT);
            int tw = textRenderer.getWidth(label);
            c.drawText(textRenderer, label, x + (w - tw) / 2, y + (h - 8) / 2, 0xFF0B0D14, false);
        }

        @Override
        public boolean click(double mx, double my, int button) {
            if (button == 0 && inside(mx, my, x, y, w, h)) {
                action.run();
                return true;
            }
            return false;
        }
    }
}
