package dev.visualfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.visualfx.fx.EffectType;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class VisualFxConfig {
    public static final float MIN_SCALE = 0.2f;
    public static final float MAX_SCALE = 3.0f;
    public static final float MAX_OFFSET = 1.3f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class Data {
        public float rightScale = 1.0f;
        public float leftScale = 1.0f;
        public float rightOffsetX = 0.0f;
        public float leftOffsetX = 0.0f;
        public boolean killEffect = true;
        public float effectVolume = 1.0f;
        public String effectType = EffectType.RANDOM.name();
    }

    public static int handCalls;

    private static Data data = new Data();

    private VisualFxConfig() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("visualfx.json");
    }

    public static void load() {
        Path p = file();
        try {
            if (Files.exists(p)) {
                Data d = GSON.fromJson(Files.readString(p), Data.class);
                if (d != null) data = d;
            }
        } catch (Exception e) {
            VisualFxClient.LOGGER.warn("Could not read visualfx.json, using defaults", e);
        }
        data.rightScale = clampF(data.rightScale, MIN_SCALE, MAX_SCALE);
        data.leftScale = clampF(data.leftScale, MIN_SCALE, MAX_SCALE);
        data.rightOffsetX = clampF(data.rightOffsetX, -MAX_OFFSET, MAX_OFFSET);
        data.leftOffsetX = clampF(data.leftOffsetX, -MAX_OFFSET, MAX_OFFSET);
        data.effectVolume = clampF(data.effectVolume, 0.1f, 1.5f);
        if (data.effectType == null) data.effectType = EffectType.RANDOM.name();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(data));
        } catch (Exception e) {
            VisualFxClient.LOGGER.warn("Could not write visualfx.json", e);
        }
    }

    private static float clampF(float v, float lo, float hi) {
        if (Float.isNaN(v)) return Math.max(lo, Math.min(hi, 1.0f));
        return Math.max(lo, Math.min(hi, v));
    }

    public static float scale(boolean right) { return right ? data.rightScale : data.leftScale; }
    public static float offsetX(boolean right) { return right ? data.rightOffsetX : data.leftOffsetX; }

    public static void setScale(boolean right, float v) {
        v = clampF(v, MIN_SCALE, MAX_SCALE);
        if (right) data.rightScale = v; else data.leftScale = v;
    }

    public static void setOffsetX(boolean right, float v) {
        v = clampF(v, -MAX_OFFSET, MAX_OFFSET);
        if (right) data.rightOffsetX = v; else data.leftOffsetX = v;
    }

    public static void resetViewmodel() {
        data.rightScale = 1.0f;
        data.leftScale = 1.0f;
        data.rightOffsetX = 0.0f;
        data.leftOffsetX = 0.0f;
        save();
    }

    public static boolean killEffect() { return data.killEffect; }
    public static void setKillEffect(boolean on) { data.killEffect = on; }

    public static float effectVolume() { return data.effectVolume; }
    public static void setEffectVolume(float v) { data.effectVolume = clampF(v, 0.1f, 1.5f); }

    public static EffectType effectType() { return EffectType.byName(data.effectType); }
    public static void setEffectType(EffectType t) { data.effectType = t.name(); }
}
