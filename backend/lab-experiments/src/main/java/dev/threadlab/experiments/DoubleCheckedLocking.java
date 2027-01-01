package dev.threadlab.experiments;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class DoubleCheckedLocking {
    static final class Config {
        int size;
        Config() { size = 42; }
    }

    private Config plain;
    private volatile Config published;
    private final AtomicInteger builds = new AtomicInteger();

    private Config get(boolean safe) {
        Config local = safe ? published : plain;
        if (local == null) {
            synchronized (this) {
                local = safe ? published : plain;
                if (local == null) {
                    builds.incrementAndGet();
                    local = new Config();
                    if (safe) published = local;
                    else plain = local; // Intentionally racy fast path for comparison.
                }
            }
        }
        return local;
    }

    public static void run(Consumer<Step> trace) throws Exception {
        new DoubleCheckedLocking().sample(false, trace);
        new DoubleCheckedLocking().sample(true, trace);
    }

    private void sample(boolean safe, Consumer<Step> trace) throws Exception {
        String mode = safe ? "Volatile" : "Plain";
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        int[] values = new int[2];
        try (var workers = new Workers()) {
            for (int i = 0; i < 2; i++) {
                int slot = i;
                workers.create("caller-" + i, () -> {
                    ready.countDown();
                    await(start);
                    values[slot] = get(safe).size;
                    return null;
                }).start();
            }
            await(ready);
            start.countDown();
            workers.finish();
        }
        trace.accept(new Step(mode, "Builds", "" + builds.get(), "The second check guards construction."));
        for (int i = 0; i < values.length; i++) {
            trace.accept(new Step(mode, "Caller " + i, "" + values[i],
                    safe ? "Volatile publication covers the fast path." : "An unlocked plain read could see incomplete state."));
        }
    }
}
