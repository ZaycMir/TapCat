package dev.visualfx.fx;

/** Procedural humanoid (feet at y = 0, facing +Z) used for TCC officers and fallback victim. */
public final class Humanoid {
    public static final int OLIVE = 0x56603a;
    public static final int OLIVE_DARK = 0x3c4429;
    public static final int VEST = 0x2c302d;
    public static final int SKIN = 0xd9a47e;
    public static final int BOOT = 0x1d1b19;
    public static final int CAP = 0x2f3822;

    private Humanoid() {}

    /**
     * @param walk   walk-cycle phase in radians
     * @param swing  leg / arm swing in degrees
     * @param bend   forward torso bend in degrees
     * @param armUp  extra forward arm raise in degrees (both arms)
     */
    public static void officer(Mesh m, float walk, float swing, float bend, float armUp) {
        draw(m, walk, swing, bend, armUp, OLIVE, OLIVE_DARK, SKIN, CAP, true);
    }

    public static void civilian(Mesh m, float walk, float swing, float bend, float armUp) {
        draw(m, walk, swing, bend, armUp, 0x2d6fb5, 0x3b3f8c, SKIN, 0x6b4a2b, false);
    }

    private static void draw(Mesh m, float walk, float swing, float bend, float armUp,
                             int shirt, int pants, int skin, int hat, boolean military) {
        m.push();
        // legs
        for (int s = -1; s <= 1; s += 2) {
            float ph = (float) Math.sin(walk + (s > 0 ? 0 : Math.PI));
            m.push();
            m.move(s * 0.13f, 0.78f, 0f);
            m.rotX(-ph * swing);
            m.box(-0.11f, -0.78f, -0.12f, 0.11f, 0f, 0.12f, pants);
            m.box(-0.12f, -0.80f, -0.15f, 0.12f, -0.56f, 0.14f, Humanoid.BOOT);
            m.pop();
        }
        // torso
        m.push();
        m.move(0f, 0.78f, 0f);
        m.rotX(bend);
        m.box(-0.25f, 0f, -0.14f, 0.25f, 0.72f, 0.14f, shirt);
        if (military) {
            m.box(-0.265f, 0.1f, -0.155f, 0.265f, 0.66f, 0.155f, VEST);
            m.box(-0.2f, 0.28f, 0.155f, -0.04f, 0.4f, 0.2f, 0x23262a);   // magazine pouches
            m.box(0.04f, 0.28f, 0.155f, 0.2f, 0.4f, 0.2f, 0x23262a);
            m.box(0.255f, 0.4f, -0.1f, 0.285f, 0.58f, 0.1f, 0xe6c229);    // yellow arm band
        }
        // head
        m.push();
        m.move(0f, 0.72f, 0f);
        m.box(-0.19f, 0f, -0.19f, 0.19f, 0.38f, 0.19f, skin);
        m.box(-0.21f, 0.27f, -0.21f, 0.21f, 0.42f, 0.21f, hat);
        if (military) m.box(-0.21f, 0.27f, 0.19f, 0.21f, 0.31f, 0.32f, hat);   // peak
        m.box(-0.1f, 0.14f, 0.19f, -0.04f, 0.2f, 0.2f, 0x20201f);               // eyes
        m.box(0.04f, 0.14f, 0.19f, 0.1f, 0.2f, 0.2f, 0x20201f);
        m.pop();
        // arms
        for (int s = -1; s <= 1; s += 2) {
            float ph = (float) Math.sin(walk + (s > 0 ? Math.PI : 0));
            m.push();
            m.move(s * 0.33f, 0.64f, 0f);
            m.rotX(-(ph * swing * 0.8f + armUp));
            m.box(-0.08f, -0.6f, -0.09f, 0.08f, 0.07f, 0.09f, shirt);
            m.box(-0.075f, -0.68f, -0.085f, 0.075f, -0.58f, 0.085f, skin);
            m.pop();
        }
        m.pop();
        m.pop();
    }
}
