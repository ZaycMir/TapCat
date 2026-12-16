package dev.visualfx.fx;

public enum EffectType {
    SHAHED("Шахед"),
    TCC("Автобус ТЦК"),
    F16("F-16 и ракета"),
    FPV("FPV-дрон"),
    BAYRAKTAR("Байрактар"),
    HIMARS("ХАЙМАРС"),
    ALL("Все вместе"),
    RANDOM("Случайный");

    private final String title;

    EffectType(String title) { this.title = title; }

    public String title() { return title; }

    /** the six real effects (no ALL / RANDOM) */
    public static EffectType[] singles() {
        return new EffectType[]{SHAHED, TCC, F16, FPV, BAYRAKTAR, HIMARS};
    }

    public EffectType next() {
        EffectType[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public EffectType prev() {
        EffectType[] v = values();
        return v[(ordinal() + v.length - 1) % v.length];
    }

    public static EffectType byName(String s) {
        if (s != null) {
            for (EffectType t : values()) {
                if (t.name().equalsIgnoreCase(s)) return t;
            }
        }
        return RANDOM;
    }
}
