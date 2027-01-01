package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class StopFlag {
    private boolean plain;
    private volatile boolean visible;

    public static void run(Consumer<Step> trace) throws Exception {
        new StopFlag().observe(false, trace);
        new StopFlag().observe(true, trace);
    }

    private void observe(boolean ordered, Consumer<Step> trace) throws Exception {
        String mode = ordered ? "Volatile" : "Plain";
        var ready = new CountDownLatch(1);
        boolean[] observed = {false};
        try (var workers = new Workers()) {
            workers.create("reader", () -> {
                ready.countDown(); // Reader to writer only.
                for (int i = 0; i < 2_000_000; i++) {
                    if (ordered ? visible : plain) {
                        observed[0] = true;
                        break;
                    }
                    Thread.onSpinWait();
                }
                return null;
            }).start();
            await(ready);
            trace.accept(new Step(mode, "Reader ready", "false", "The reader may exhaust its budget before the write."));
            if (ordered) visible = true;
            else plain = true;
            trace.accept(new Step(mode, "Write", "true", "No latch or logging inside the polling loop."));
            workers.finish();
            trace.accept(new Step(mode, "After join", observed[0] ? "Seen" : "Limit",
                    ordered ? "A subsequent volatile read sees the write. Scheduling is unbounded."
                            : "No visibility guarantee. Even a successful run leaves the race intact."));
        }
    }
}
