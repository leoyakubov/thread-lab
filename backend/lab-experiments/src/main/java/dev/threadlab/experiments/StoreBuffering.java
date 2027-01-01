package dev.threadlab.experiments;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class StoreBuffering {
    static final int TRIALS = 1000;
    private int x, y, a, b;
    private volatile int vx, vy;

    public static void run(Consumer<Step> trace) throws Exception {
        new StoreBuffering().sample(false, trace);
        new StoreBuffering().sample(true, trace);
    }

    private void sample(boolean ordered, Consumer<Step> trace) throws Exception {
        var counts = new int[4];
        // Only the barrier action collects results and resets the next round.
        var round = new CyclicBarrier(2, () -> {
            counts[2 * a + b]++;
            a = b = x = y = vx = vy = 0;
        });
        try (var workers = new Workers()) {
            workers.create("left", () -> {
                for (int i = 0; i < TRIALS; i++) {
                    if (ordered) { vx = 1; a = vy; }
                    else { x = 1; a = y; }
                    round.await(2, TimeUnit.SECONDS);
                }
                return null;
            }).start();
            workers.create("right", () -> {
                for (int i = 0; i < TRIALS; i++) {
                    if (ordered) { vy = 1; b = vx; }
                    else { y = 1; b = x; }
                    round.await(2, TimeUnit.SECONDS);
                }
                return null;
            }).start();
            workers.finish();
        }
        if (ordered && counts[0] != 0) throw new IllegalStateException("Impossible volatile outcome");
        for (int n = 0; n < counts.length; n++) {
            trace.accept(new Step(ordered ? "Volatile" : "Plain", (n / 2) + ", " + (n % 2),
                    "" + counts[n], ordered && n == 0 ? "Forbidden by volatile synchronization order."
                            : "Allowed. A zero count only means this sample missed it.", counts[n]));
        }
    }
}
