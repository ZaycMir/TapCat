package dev.strikefx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** All flying things. */
public final class Shots {
    private Shots() {}

    private static final List<Shot> ACTIVE = new ArrayList<>();
    private static final List<Shot> PENDING = new ArrayList<>();

    public static void add(Shot s) { PENDING.add(s); }

    public static List<Shot> all() { return ACTIVE; }

    public static int count() { return ACTIVE.size() + PENDING.size(); }

    public static void tick() {
        ACTIVE.addAll(PENDING);
        PENDING.clear();
        Iterator<Shot> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Shot s = it.next();
            try {
                s.tick();
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.error("Shot failed, removing it", t);
                s.kill();
            }
            if (s.dead) it.remove();
        }
    }

    public static void clear() {
        for (Shot s : ACTIVE) s.kill();
        for (Shot s : PENDING) s.kill();
        ACTIVE.clear();
        PENDING.clear();
    }
}
