package dev.strikefx;

import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Air-defence sites: shoot interceptor missiles at every incoming strike in range. */
public final class AirDefense {
    private AirDefense() {}

    private static final double RANGE = 115.0;
    private static final List<Site> SITES = new ArrayList<>();
    private static int tickCounter;

    static final class Site {
        final ServerWorld w;
        final Vec3d pos;
        Visual base, launcher;
        int cooldown;

        Site(ServerWorld w, Vec3d pos) {
            this.w = w;
            this.pos = pos;
        }

        void ensureVisuals() {
            if (!w.isChunkLoaded(BlockPos.ofFloored(pos))) return;
            if (base == null || !base.valid()) {
                if (base != null) base.remove();
                base = new Visual(w, Models.SITE_BASE, pos, 0f, 0f);
            }
            if (launcher == null || !launcher.valid()) {
                if (launcher != null) launcher.remove();
                launcher = new Visual(w, Models.SITE_LAUNCHER, pos.add(0, 1.5, 0), 0f, -55f);
            }
        }

        void removeVisuals() {
            if (base != null) base.remove();
            if (launcher != null) launcher.remove();
            base = null;
            launcher = null;
        }
    }

    public static int count() { return SITES.size(); }

    public static void add(ServerWorld w, Vec3d pos) {
        Site s = new Site(w, pos);
        SITES.add(s);
        s.ensureVisuals();
        save();
    }

    /** removes the closest site within {@code within} blocks */
    public static boolean removeNear(ServerWorld w, Vec3d pos, double within) {
        Site best = null;
        double bd = within;
        for (Site s : SITES) {
            if (s.w != w) continue;
            double d = s.pos.distanceTo(pos);
            if (d <= bd) {
                bd = d;
                best = s;
            }
        }
        if (best == null) return false;
        best.removeVisuals();
        SITES.remove(best);
        save();
        return true;
    }

    public static int clearAll() {
        int n = SITES.size();
        for (Site s : SITES) s.removeVisuals();
        SITES.clear();
        save();
        return n;
    }

    public static List<String> describe() {
        List<String> out = new ArrayList<>();
        for (Site s : SITES) {
            out.add(String.format("%s  %.0f %.0f %.0f", s.w.getRegistryKey().getValue(), s.pos.x, s.pos.y, s.pos.z));
        }
        return out;
    }

    private static void save() {
        List<StrikeConfig.SiteData> list = StrikeConfig.sites();
        list.clear();
        for (Site s : SITES) {
            StrikeConfig.SiteData d = new StrikeConfig.SiteData();
            d.dim = s.w.getRegistryKey().getValue().toString();
            d.x = s.pos.x;
            d.y = s.pos.y;
            d.z = s.pos.z;
            list.add(d);
        }
        StrikeConfig.save();
    }

    public static void load(MinecraftServer server) {
        SITES.clear();
        for (StrikeConfig.SiteData d : StrikeConfig.sites()) {
            try {
                RegistryKey<World> key = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(d.dim));
                ServerWorld w = server.getWorld(key);
                if (w != null) SITES.add(new Site(w, new Vec3d(d.x, d.y, d.z)));
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.warn("Bad air defence entry " + d.dim, t);
            }
        }
    }

    /** server stops: drop the display entities, the sites stay in the config */
    public static void shutdown() {
        for (Site s : SITES) s.removeVisuals();
        SITES.clear();
    }

    public static void tick() {
        tickCounter++;
        Iterator<Site> it = SITES.iterator();
        while (it.hasNext()) {
            Site s = it.next();
            if (tickCounter % 20 == 0) s.ensureVisuals();
            if (s.cooldown > 0) {
                s.cooldown--;
                continue;
            }
            Shot best = null;
            double bd = RANGE;
            for (Shot sh : Shots.all()) {
                if (sh.world() != s.w || !sh.hostile || sh.dead || sh.targetedBy >= 2) continue;
                double d = sh.pos.distanceTo(s.pos);
                if (d < bd && sh.pos.y > s.pos.y - 3) {
                    bd = d;
                    best = sh;
                }
            }
            if (best == null) continue;

            double yaw = Math.toDegrees(Math.atan2(-(best.pos.x - s.pos.x), best.pos.z - s.pos.z));
            if (s.launcher != null && s.launcher.valid()) s.launcher.move(s.pos.add(0, 1.5, 0), (float) yaw, -55f);
            double chance = Math.min(1.0, best.interceptChance * StrikeConfig.pvoSkill());
            Shots.add(new Interceptor(s.w, s.pos.add(0, 2.4, 0), best, chance));
            s.cooldown = 30;
        }
    }
}
