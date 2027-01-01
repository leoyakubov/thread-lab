package dev.threadlab.experiments;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class VolatileCounter {
    private volatile int count;

    public static void run(Consumer<Step> trace) throws Exception {
        var shared = new VolatileCounter();
        var bothRead = new CountDownLatch(2);
        var atomic = new AtomicInteger();
        try (var workers = new Workers()) {
            for (String id : new String[]{"A", "B"}) {
                workers.create(id, () -> {
                    int local = shared.count;
                    trace.accept(new Step(id, "Read", "" + local, "Save a private copy."));
                    bothRead.countDown();
                    await(bothRead);
                    shared.count = local + 1;
                    trace.accept(new Step(id, "Write", "" + (local + 1), "Both workers computed the same next value."));
                    return null;
                }).start();
            }
            workers.finish();
        }
        trace.accept(new Step("Volatile", "Total", "" + shared.count, "Two writes, one increment.", shared.count));
        try (var workers = new Workers()) {
            for (String id : new String[]{"A", "B"}) {
                workers.create(id, () -> {
                    atomic.incrementAndGet();
                    return null;
                }).start();
            }
            workers.finish();
        }
        trace.accept(new Step("Atomic", "Total", "" + atomic.get(), "Each increment has a single effect.", atomic.get()));
    }
}
