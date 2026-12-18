package dev.powerroulette.util;

import dev.powerroulette.PowerRoulette;
import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Runs multi-tick animations and delayed effects on the server thread.
 * Every power's "dramatic animation" is built from these tasks.
 */
public final class Scheduler {

    /** Return true when the task is finished. {@code age} starts at 0. */
    public interface Task {
        boolean tick(int age);
    }

    private static final class Entry {
        final Task task;
        final Entity owner;
        int age;

        Entry(Task task, Entity owner) {
            this.task = task;
            this.owner = owner;
        }
    }

    private static final List<Entry> TASKS = new ArrayList<>();
    private static final List<Entry> PENDING = new ArrayList<>();

    private Scheduler() {
    }

    /** Runs until the task returns true, or the owner is gone (owner may be null). */
    public static void run(Entity owner, Task task) {
        PENDING.add(new Entry(task, owner));
    }

    /** Runs {@code body} once per tick, for {@code ticks} ticks (age 0 .. ticks-1). */
    public static void repeat(Entity owner, int ticks, IntConsumer body) {
        run(owner, age -> {
            body.accept(age);
            return age >= ticks - 1;
        });
    }

    /** Runs {@code body} once, after {@code delay} ticks. */
    public static void later(Entity owner, int delay, Runnable body) {
        run(owner, age -> {
            if (age >= delay) {
                body.run();
                return true;
            }
            return false;
        });
    }

    public static void tick() {
        if (!PENDING.isEmpty()) {
            TASKS.addAll(PENDING);
            PENDING.clear();
        }
        Iterator<Entry> it = TASKS.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            if (e.owner != null && (e.owner.isRemoved() || !e.owner.isAlive())) {
                it.remove();
                continue;
            }
            boolean done;
            try {
                done = e.task.tick(e.age);
            } catch (Throwable t) {
                PowerRoulette.LOG.error("Power animation failed and was stopped", t);
                done = true;
            }
            e.age++;
            if (done) it.remove();
        }
    }

    public static void clear() {
        TASKS.clear();
        PENDING.clear();
    }
}
