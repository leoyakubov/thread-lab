package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class SynchronizedCounter {
    public static void run(Consumer<Step> trace) throws Exception {
        Object monitor = new Object();
        int[] progress = {0};
        var start = new CountDownLatch(1);
        try (var workers = new Workers()) {
            for (String name : new String[]{"A", "B"}) {
                workers.create(name, () -> {
                    await(start);
                    synchronized (monitor) {
                        trace.accept(new Step(name, "Read", "" + progress[0], "Owns the shared monitor.", progress[0]));
                        progress[0]++;
                        trace.accept(new Step(name, "Write", "" + progress[0], "Still inside the same block.", progress[0]));
                    }
                    return null;
                }).start();
            }
            start.countDown();
            workers.finish();
            trace.accept(new Step("Caller", "Final count", "" + progress[0], "Both increments survived.", progress[0]));
        }
    }
}
