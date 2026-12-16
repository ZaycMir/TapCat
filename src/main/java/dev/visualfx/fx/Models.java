package dev.visualfx.fx;

/** Procedural vehicle / weapon models. All models point to +Z, Y is up. */
public final class Models {
    private Models() {}

    private static final int DARK = 0x363a40;

    // ======================================================================= F-16
    public static void f16(Mesh m, boolean burner, float flick, boolean missileAttached) {
        final int G = 0x8d949d, G2 = 0x6c737c, GLASS = 0x2a3d52;
        // fuselage
        m.loft(-7.0f, 0.5f, 0.55f, -3.0f, 0.75f, 0.8f, 12, G);
        m.loft(-3.0f, 0.75f, 0.8f, 1.5f, 0.8f, 0.75f, 12, G);
        m.loft(1.5f, 0.8f, 0.75f, 5.2f, 0.28f, 0.3f, 12, G2);
        m.loft(5.2f, 0.28f, 0.3f, 7.5f, 0.03f, 0.03f, 8, DARK);
        // chin intake
        m.box(-0.55f, -1.05f, 0.6f, 0.55f, -0.3f, 3.6f, DARK);
        m.box(-0.5f, -0.98f, 3.6f, 0.5f, -0.35f, 3.62f, 0x0f1012);
        // canopy
        m.push();
        m.move(0f, 0.6f, 0f);
        m.loft(1.0f, 0.32f, 0.26f, 2.6f, 0.5f, 0.42f, 10, GLASS);
        m.loft(2.6f, 0.5f, 0.42f, 4.4f, 0.06f, 0.06f, 10, GLASS);
        m.pop();
        // wing
        m.slab(new float[]{0.7f, 1.8f, 4.9f, -1.4f, 4.9f, -3.3f, 0.7f, -3.7f, -0.7f, -3.7f, -4.9f, -3.3f, -4.9f, -1.4f, -0.7f, 1.8f},
                -0.14f, -0.03f, G);
        // tailplanes
        m.slab(new float[]{0.6f, -4.9f, 2.9f, -6.3f, 2.9f, -7.0f, 0.6f, -7.1f, -0.6f, -7.1f, -2.9f, -7.0f, -2.9f, -6.3f, -0.6f, -4.9f},
                -0.1f, 0.0f, G2);
        // vertical fin
        m.push();
        m.move(0f, 0.3f, 0f);
        m.rotZ(90f);
        m.slab(new float[]{0.4f, -3.4f, 3.3f, -6.0f, 3.3f, -7.1f, 0.4f, -7.1f}, -0.05f, 0.05f, G2);
        m.pop();
        // ventral strakes
        m.box(-0.04f, -1.0f, -6.6f, 0.04f, -0.3f, -5.4f, G2);
        // nozzle
        m.loft(-7.0f, 0.52f, 0.52f, -7.9f, 0.46f, 0.46f, 12, DARK);
        m.cap(-7.9f, 0.44f, 0.44f, 12, 0x1a1b1d, -1);
        // wing-tip missiles
        for (int sx = -1; sx <= 1; sx += 2) {
            m.push();
            m.move(sx * 5.0f, -0.07f, -0.8f);
            m.cylinder(-1.3f, 1.3f, 0.09f, 8, 0xcfd2d6);
            m.loft(1.3f, 0.09f, 1.7f, 0.02f, 8, 0x2b2d30);
            m.box(-0.28f, -0.008f, -1.3f, 0.28f, 0.008f, -0.8f, 0xcfd2d6);
            m.box(-0.008f, -0.28f, -1.3f, 0.008f, 0.28f, -0.8f, 0xcfd2d6);
            m.pop();
        }
        // pylon + attached weapon (the one that gets dropped)
        if (missileAttached) {
            m.push();
            m.move(-2.1f, -0.55f, -0.2f);
            m.box(-0.05f, 0.1f, -0.5f, 0.05f, 0.45f, 0.5f, DARK);
            m.move(0f, -0.1f, 0f);
            missile(m, false, 0f);
            m.pop();
        } else {
            m.push();
            m.move(-2.1f, -0.55f, -0.2f);
            m.box(-0.05f, 0.1f, -0.5f, 0.05f, 0.45f, 0.5f, DARK);
            m.pop();
        }
        // a second pylon with a fuel tank on the other side
        m.push();
        m.move(2.1f, -0.7f, -0.3f);
        m.box(-0.05f, 0.25f, -0.5f, 0.05f, 0.6f, 0.5f, DARK);
        m.loft(-1.2f, 0.14f, 0.0f, 0.3f, 0.3f, 0.3f, 8, G2);
        m.pop();

        if (burner) afterburner(m, flick);
    }

    private static void afterburner(Mesh m, float flick) {
        m.glass = true;
        int old = m.pushEmissive();
        m.alpha = 170;
        m.loft(-7.9f, 0.42f, 0.42f, -7.9f - 4.2f * flick, 0.02f, 0.02f, 10, 0xff8a2a);
        m.alpha = 215;
        m.loft(-7.9f, 0.24f, 0.24f, -7.9f - 2.4f * flick, 0.01f, 0.01f, 10, 0xfff0c0);
        m.popEmissive(old);
        m.glass = false;
        m.alpha = 255;
    }

    // ======================================================================= air-to-ground missile
    public static void missile(Mesh m, boolean flame, float flick) {
        final int W = 0xdcddd8, G = 0x8d949d;
        m.cylinder(-1.2f, 0.9f, 0.15f, 10, W);
        m.loft(0.9f, 0.15f, 1.4f, 0.05f, 10, 0x2f3236);
        m.cap(1.4f, 0.05f, 0.05f, 10, 0x1d1f21, 1);
        m.box(-0.55f, -0.012f, -0.25f, 0.55f, 0.012f, 0.35f, G);
        m.box(-0.012f, -0.55f, -0.25f, 0.012f, 0.55f, 0.35f, G);
        m.box(-0.38f, -0.012f, -1.2f, 0.38f, 0.012f, -0.9f, G);
        m.box(-0.012f, -0.38f, -1.2f, 0.012f, 0.38f, -0.9f, G);
        m.box(-0.155f, -0.155f, 0.5f, 0.155f, 0.155f, 0.56f, 0xd2a52a);
        if (flame) {
            m.glass = true;
            int old = m.pushEmissive();
            m.alpha = 190;
            m.loft(-1.2f, 0.13f, 0.13f, -1.2f - 2.8f * flick, 0.01f, 0.01f, 8, 0xff9a30);
            m.alpha = 230;
            m.loft(-1.2f, 0.07f, 0.07f, -1.2f - 1.5f * flick, 0.005f, 0.005f, 8, 0xfff4d0);
            m.popEmissive(old);
            m.glass = false;
            m.alpha = 255;
        }
    }

    // ======================================================================= MLRS rocket
    public static void rocket(Mesh m, boolean flame, float flick) {
        final int BODY = 0x6e7352, BAND = 0xd8d3b0, NOSE = 0x2c2f2c;
        m.cylinder(-2.0f, 1.55f, 0.17f, 10, BODY);
        m.cap(-2.0f, 0.17f, 0.17f, 10, 0x1d1f1c, -1);
        m.loft(1.55f, 0.17f, 2.3f, 0.05f, 10, NOSE);
        m.box(-0.175f, -0.175f, 0.2f, 0.175f, 0.175f, 0.32f, BAND);
        m.box(-0.175f, -0.175f, -1.0f, 0.175f, 0.175f, -0.9f, BAND);
        for (int i = 0; i < 4; i++) {
            m.push();
            m.rotZ(i * 90f);
            m.box(-0.012f, 0.1f, -2.0f, 0.012f, 0.62f, -1.35f, 0x3f4430);
            m.box(-0.01f, 0.12f, 1.45f, 0.01f, 0.36f, 1.7f, 0x3f4430);
            m.pop();
        }
        if (flame) {
            m.glass = true;
            int old = m.pushEmissive();
            m.alpha = 185;
            m.loft(-2.0f, 0.15f, 0.15f, -2.0f - 4.2f * flick, 0.01f, 0.01f, 8, 0xff8a28);
            m.alpha = 225;
            m.loft(-2.0f, 0.08f, 0.08f, -2.0f - 2.2f * flick, 0.005f, 0.005f, 8, 0xfff2c0);
            m.popEmissive(old);
            m.glass = false;
            m.alpha = 255;
        }
    }

    // ======================================================================= small glide bomb (MAM-L like)
    public static void bomb(Mesh m) {
        final int B = 0x6c744c;
        m.cylinder(-0.5f, 0.4f, 0.07f, 8, B);
        m.loft(0.4f, 0.07f, 0.58f, 0.02f, 8, 0x2b2d2a);
        m.box(-0.3f, -0.008f, -0.1f, 0.3f, 0.008f, 0.12f, 0x484e34);
        m.box(-0.008f, -0.3f, -0.1f, 0.008f, 0.3f, 0.12f, 0x484e34);
        m.box(-0.18f, -0.008f, -0.5f, 0.18f, 0.008f, -0.36f, 0x484e34);
        m.box(-0.008f, -0.18f, -0.5f, 0.008f, 0.18f, -0.36f, 0x484e34);
    }

    // ======================================================================= Bayraktar TB2
    public static void tb2(Mesh m, float propDeg, boolean bombLeft, boolean bombRight) {
        final int W = 0xe9ebec, W2 = 0xd9dcde, D = 0x3a3d40, BLUE = 0x0057b7, YEL = 0xffd700;
        // fuselage + boom
        m.loft(-3.4f, 0.05f, 0.06f, -2.2f, 0.1f, 0.12f, 8, W2);
        m.loft(-2.2f, 0.1f, 0.12f, -0.5f, 0.27f, 0.3f, 10, W);
        m.loft(-0.5f, 0.27f, 0.3f, 1.8f, 0.3f, 0.33f, 10, W);
        m.loft(1.8f, 0.3f, 0.33f, 2.6f, 0.1f, 0.12f, 10, W);
        m.box(-0.09f, -0.5f, 1.6f, 0.09f, -0.3f, 1.95f, D);        // sensor turret
        m.box(-0.05f, 0.26f, 0.4f, 0.05f, 0.34f, 0.9f, D);         // sat-com bump
        // straight, long wing
        m.slab(new float[]{0.2f, 0.65f, 6.2f, 0.4f, 6.2f, -0.05f, 0.2f, -0.3f, -0.2f, -0.3f, -6.2f, -0.05f, -6.2f, 0.4f, -0.2f, 0.65f},
                -0.035f, 0.035f, W);
        m.box(6.15f, -0.04f, -0.05f, 6.25f, 0.04f, 0.4f, YEL);
        m.box(-6.25f, -0.04f, -0.05f, -6.15f, 0.04f, 0.4f, BLUE);
        // inverted V tail
        for (int sx = -1; sx <= 1; sx += 2) {
            m.push();
            m.move(0f, 0.02f, -3.0f);
            m.rotZ(sx * -38f);
            float s = sx;
            m.slab(new float[]{0f, 0.15f, s * 1.5f, -0.05f, s * 1.5f, -0.45f, 0f, -0.55f}, -0.03f, 0.03f, W);
            m.box(sx > 0 ? 1.28f : -1.5f, -0.034f, -0.3f, sx > 0 ? 1.5f : -1.28f, 0.034f, 0.0f, sx > 0 ? YEL : BLUE);
            m.pop();
        }
        // pusher engine + prop
        m.cylinder(-3.6f, -3.35f, 0.1f, 8, D);
        m.push();
        m.move(0f, 0f, -3.62f);
        m.rotZ(propDeg);
        m.box(-0.62f, -0.035f, -0.012f, 0.62f, 0.035f, 0.012f, 0x1b1c1e);
        m.pop();
        m.glass = true;
        m.alpha = 50;
        m.cap(-3.64f, 0.62f, 0.62f, 16, 0x999999, -1);
        m.glass = false;
        m.alpha = 255;
        // weapons
        if (bombLeft) {
            m.push();
            m.move(-1.7f, -0.12f, 0.1f);
            m.scale(0.9f, 0.9f, 0.9f);
            bomb(m);
            m.pop();
        }
        if (bombRight) {
            m.push();
            m.move(1.7f, -0.12f, 0.1f);
            m.scale(0.9f, 0.9f, 0.9f);
            bomb(m);
            m.pop();
        }
    }
}
