package dev.strikefx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Tiny scheduler: tasks run once per server tick until they return false. */
public final class Tasks {
    private Tasks() {}

    public interface Task {
        boolean tick();
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> ADD = new ArrayList<>();

    public static void add(Task t) { ADD.add(t); }

    public static void later(int ticks, Runnable r) {
        final int[] left = {ticks};
        add(() -> {
            if (--left[0] > 0) return true;
            try {
                r.run();
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.error("Scheduled task failed", t);
            }
            return false;
        });
    }

    public static void tick() {
        TASKS.addAll(ADD);
        ADD.clear();
        Iterator<Task> it = TASKS.iterator();
        while (it.hasNext()) {
            boolean keep;
            try {
                keep = it.next().tick();
            } catch (Throwable t) {
                StrikeFxMod.LOGGER.error("Task failed", t);
                keep = false;
            }
            if (!keep) it.remove();
        }
    }

    public static void clear() {
        TASKS.clear();
        ADD.clear();
    }
}
