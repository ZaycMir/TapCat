package dev.strikefx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class StrikeConfig {
    private StrikeConfig() {}

    public static final class SiteData {
        public String dim = "minecraft:overworld";
        public double x, y, z;
    }

    public static final class Data {
        public boolean breakBlocks = true;
        public double scale = 1.0;
        public double pvoSkill = 1.0;
        public List<SiteData> sites = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data = new Data();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("strikefx.json");
    }

    public static void load() {
        try {
            Path p = file();
            if (Files.exists(p)) {
                Data d = GSON.fromJson(Files.readString(p), Data.class);
                if (d != null) data = d;
            }
        } catch (Exception e) {
            StrikeFxMod.LOGGER.warn("Could not read strikefx.json", e);
        }
        if (data.sites == null) data.sites = new ArrayList<>();
        data.scale = Math.max(0.3, Math.min(3.0, data.scale));
        data.pvoSkill = Math.max(0.0, Math.min(1.5, data.pvoSkill));
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(data));
        } catch (Exception e) {
            StrikeFxMod.LOGGER.warn("Could not write strikefx.json", e);
        }
    }

    public static boolean breakBlocks() { return data.breakBlocks; }
    public static void setBreakBlocks(boolean v) { data.breakBlocks = v; save(); }

    public static double scale() { return data.scale; }
    public static void setScale(double v) { data.scale = Math.max(0.3, Math.min(3.0, v)); save(); }

    public static double pvoSkill() { return data.pvoSkill; }
    public static void setPvoSkill(double v) { data.pvoSkill = Math.max(0.0, Math.min(1.5, v)); save(); }

    public static List<SiteData> sites() { return data.sites; }
}
