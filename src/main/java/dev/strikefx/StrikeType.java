package dev.strikefx;

public enum StrikeType {
    CRUISE("cruise", "Крылатая ракета"),
    BALLISTIC("ballistic", "Баллистическая ракета"),
    FPV("fpv", "FPV-дрон"),
    HIMARS("himars", "ХАЙМАРС (залп)"),
    F16("f16", "F-16 с бомбой"),
    SHAHED("shahed", "Шахед");

    public final String id;
    public final String title;

    StrikeType(String id, String title) {
        this.id = id;
        this.title = title;
    }
}
