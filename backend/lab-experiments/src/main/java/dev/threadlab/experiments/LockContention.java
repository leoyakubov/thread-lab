package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class LockContention {
    public static void run(Consumer<Step> trace) throws Exception {
        for (boolean wide : new boolean[]{true, false}) {
            Object lock = new Object();
            int[] count = {0};
            var ready = new CountDownLatch(3);
            var start = new CountDownLatch(1);
            var samples = new Step[3];
            try (var workers = new Workers()) {
                for (int i = 0; i < samples.length; i++) {
                    int id = i;
                    workers.create("W" + i, () -> {
                        ready.countDown();
                        await(start);
                        if (!wide) Thread.sleep(60);
                        long request = System.nanoTime();
                        long entered;
                        long done;
                        synchronized (lock) {
                            entered = System.nanoTime();
                            if (wide) Thread.sleep(60);
                            count[0]++;
                            done = System.nanoTime();
                        }
                        double wait = (entered - request) / 1e6;
                        double hold = (done - entered) / 1e6;
                        samples[id] = new Step(wide ? "Wide" : "Narrow", "W" + id + " wait",
                                millis(wait), "Time inside monitor: " + millis(hold), wait);
                        return null;
                    }).start();
                }
                await(ready);
                long zero = System.nanoTime();
                start.countDown();
                workers.finish();
                double elapsed = (System.nanoTime() - zero) / 1e6;
                for (var sample : samples) trace.accept(sample);
                trace.accept(new Step(wide ? "Wide" : "Narrow", "Batch total", millis(elapsed),
                        count[0] + " updates · " + Math.round(3000 / elapsed) + " updates/s", elapsed));
            }
        }
    }

    private static String millis(double value) {
        return String.format(java.util.Locale.ROOT, "%.3f ms", value);
    }
}
