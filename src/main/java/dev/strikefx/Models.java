package dev.strikefx;

/** Models built from vanilla block displays (every player sees them, no resource pack). */
public final class Models {
    private Models() {}

    private static final String WHITE = "minecraft:white_concrete";
    private static final String LGRAY = "minecraft:light_gray_concrete";
    private static final String GRAY = "minecraft:gray_concrete";
    private static final String BLACK = "minecraft:black_concrete";
    private static final String RED = "minecraft:red_concrete";
    private static final String GREEN = "minecraft:green_concrete";
    private static final String GLASS = "minecraft:gray_stained_glass";

    public static final Part[] CRUISE = {
            new Part(LGRAY, .34f, .34f, 2.8f, 0, 0, 0),
            new Part(BLACK, .26f, .26f, .55f, 0, 0, 1.6f),
            new Part(GRAY, 1.7f, .05f, .6f, 0, 0, -.6f),
            new Part(GRAY, .05f, 1.0f, .5f, 0, 0, -1.2f),
    };

    public static final Part[] BALLISTIC = {
            new Part(WHITE, .55f, .55f, 4.2f, 0, 0, 0),
            new Part(RED, .45f, .45f, 1.0f, 0, 0, 2.6f),
            new Part(BLACK, .58f, .58f, .22f, 0, 0, 1.0f),
            new Part(GRAY, 1.8f, .07f, .9f, 0, 0, -1.7f),
            new Part(GRAY, .07f, 1.8f, .9f, 0, 0, -1.7f),
            new Part(BLACK, .4f, .4f, .4f, 0, 0, -2.3f),
    };

    public static final Part[] ROCKET = {
            new Part(GREEN, .4f, .4f, 3.4f, 0, 0, 0),
            new Part(BLACK, .3f, .3f, .7f, 0, 0, 2.0f),
            new Part(GRAY, 1.2f, .06f, .6f, 0, 0, -1.5f),
            new Part(GRAY, .06f, 1.2f, .6f, 0, 0, -1.5f),
    };

    public static final Part[] FPV = {
            new Part(BLACK, .28f, .12f, .34f, 0, 0, 0),
            new Part(BLACK, .95f, .04f, .07f, 0, 0, 0, 45f),
            new Part(BLACK, .95f, .04f, .07f, 0, 0, 0, -45f),
            new Part(GLASS, .34f, .02f, .34f, .336f, .07f, .336f),
            new Part(GLASS, .34f, .02f, .34f, -.336f, .07f, .336f),
            new Part(GLASS, .34f, .02f, .34f, .336f, .07f, -.336f),
            new Part(GLASS, .34f, .02f, .34f, -.336f, .07f, -.336f),
            new Part(GREEN, .13f, .13f, .42f, 0, -.13f, .1f),
            new Part("minecraft:blue_concrete", .16f, .1f, .3f, 0, .11f, -.05f),
    };

    public static final Part[] SHAHED = {
            new Part(WHITE, .32f, .32f, 3.4f, 0, 0, 0),
            new Part(GRAY, .22f, .22f, .6f, 0, 0, 2.0f),
            new Part(LGRAY, 2.8f, .05f, 1.1f, 0, 0, -.7f),
            new Part(GRAY, .05f, .55f, .5f, 1.4f, .25f, -1.1f),
            new Part(GRAY, .05f, .55f, .5f, -1.4f, .25f, -1.1f),
    };

    public static final Part[] F16 = {
            new Part(LGRAY, .85f, .8f, 6.5f, 0, 0, 0),
            new Part(GRAY, .5f, .5f, 1.8f, 0, 0, 4.0f),
            new Part("minecraft:tinted_glass", .5f, .45f, 1.6f, 0, .55f, 1.2f),
            new Part(BLACK, .7f, .4f, 1.4f, 0, -.5f, 1.0f),
            new Part(LGRAY, 5.2f, .08f, 2.2f, 0, 0, -.6f),
            new Part(LGRAY, 2.6f, .06f, 1.0f, 0, 0, -3.2f),
            new Part(LGRAY, .07f, 1.5f, 1.5f, 0, 1.0f, -2.9f),
            new Part(BLACK, .6f, .6f, .6f, 0, 0, -3.7f),
    };

    public static final Part[] INTERCEPTOR = {
            new Part(WHITE, .22f, .22f, 2.0f, 0, 0, 0),
            new Part(RED, .18f, .18f, .4f, 0, 0, 1.2f),
            new Part(GRAY, .9f, .04f, .4f, 0, 0, -.8f),
            new Part(GRAY, .04f, .9f, .4f, 0, 0, -.8f),
    };

    public static final Part[] SITE_BASE = {
            new Part(GRAY, 2.6f, .4f, 2.6f, 0, .2f, 0),
            new Part(LGRAY, 1.4f, .7f, 1.4f, 0, .75f, 0),
            new Part(BLACK, .5f, .5f, .5f, 0, 1.25f, 0),
    };

    public static final Part[] SITE_LAUNCHER = {
            new Part(BLACK, .35f, .35f, 2.4f, -.4f, 0, 0),
            new Part(BLACK, .35f, .35f, 2.4f, .4f, 0, 0),
            new Part(RED, .3f, .3f, .15f, -.4f, 0, 1.2f),
            new Part(RED, .3f, .3f, .15f, .4f, 0, 1.2f),
    };

    // ------------------------------------------------------------------ tank (y = 0 is the ground)
    private static final String OLIVE = "minecraft:green_concrete";
    private static final String DARK = "minecraft:black_concrete";

    public static final Part[] TANK_HULL = {
            new Part(DARK, .75f, .8f, 6.4f, 1.4f, .45f, 0),
            new Part(DARK, .75f, .8f, 6.4f, -1.4f, .45f, 0),
            new Part(GRAY, .85f, .14f, 6.2f, 1.4f, .95f, 0),
            new Part(GRAY, .85f, .14f, 6.2f, -1.4f, .95f, 0),
            new Part(OLIVE, 2.2f, .7f, 5.8f, 0, .95f, 0),
            new Part(OLIVE, 2.2f, .45f, 1.5f, 0, 1.2f, 2.6f),
            new Part(GRAY, 2.0f, .28f, 1.6f, 0, 1.45f, -2.0f),
            new Part(DARK, .4f, .3f, .3f, .7f, 1.1f, 3.15f),
            new Part(DARK, .4f, .3f, .3f, -.7f, 1.1f, 3.15f),
    };
    public static final Part[] TANK_TURRET = {
            new Part(OLIVE, 2.0f, .85f, 2.6f, 0, .42f, -.1f),
            new Part(OLIVE, 1.5f, .3f, 1.0f, 0, .65f, .9f),
            new Part(GRAY, .95f, .7f, .55f, 0, .42f, 1.4f),
            new Part(DARK, .55f, .16f, .55f, .55f, .93f, -.5f),
            new Part(DARK, .06f, 1.3f, .06f, -.85f, 1.1f, -1.1f),
            new Part(GRAY, .5f, .28f, .6f, -.5f, 1.0f, .2f),
    };
    public static final Part[] TANK_GUN = {
            new Part(GRAY, .42f, .42f, .9f, 0, 0, .35f),
            new Part(GRAY, .22f, .22f, 4.2f, 0, 0, 2.5f),
            new Part(DARK, .34f, .34f, .45f, 0, 0, 4.4f),
    };

    // ------------------------------------------------------------------ BTR (8x8 wheeled APC)
    public static final Part[] BTR_HULL = {
            new Part(OLIVE, 2.5f, 1.15f, 6.8f, 0, 1.15f, 0),
            new Part(OLIVE, 2.3f, .55f, 1.6f, 0, .8f, 3.5f),
            new Part(OLIVE, 2.3f, .3f, 3.0f, 0, 1.85f, -1.6f),
            new Part(GLASS, .08f, .35f, 1.2f, 1.27f, 1.4f, 1.8f),
            new Part(GLASS, .08f, .35f, 1.2f, -1.27f, 1.4f, 1.8f),
            new Part(GLASS, 1.6f, .3f, .08f, 0, 1.55f, 3.45f),
            new Part(DARK, .5f, 1.0f, 1.0f, 1.45f, .5f, -2.55f),
            new Part(DARK, .5f, 1.0f, 1.0f, 1.45f, .5f, -.85f),
            new Part(DARK, .5f, 1.0f, 1.0f, 1.45f, .5f, .85f),
            new Part(DARK, .5f, 1.0f, 1.0f, 1.45f, .5f, 2.55f),
            new Part(DARK, .5f, 1.0f, 1.0f, -1.45f, .5f, -2.55f),
            new Part(DARK, .5f, 1.0f, 1.0f, -1.45f, .5f, -.85f),
            new Part(DARK, .5f, 1.0f, 1.0f, -1.45f, .5f, .85f),
            new Part(DARK, .5f, 1.0f, 1.0f, -1.45f, .5f, 2.55f),
    };
    public static final Part[] BTR_TURRET = {
            new Part(OLIVE, 1.3f, .55f, 1.5f, 0, .28f, 0),
            new Part(GRAY, .5f, .35f, .5f, 0, .72f, -.3f),
            new Part(DARK, .05f, .9f, .05f, -.5f, .8f, -.6f),
    };
    public static final Part[] BTR_GUN = {
            new Part(GRAY, .22f, .22f, .5f, 0, 0, .25f),
            new Part(DARK, .12f, .12f, 2.0f, 0, 0, 1.3f),
            new Part(DARK, .2f, .2f, .25f, 0, 0, 2.35f),
    };
}
