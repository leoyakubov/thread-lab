package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class ProducerConsumer {
    public static void run(Consumer<Step> trace) throws Exception {
        var empty = new CountDownLatch(1);
        var full = new CountDownLatch(1);
        var queue = new BoundedBuffer<Integer>(2) {
            @Override void observe(String action, String snapshot, int size) {
                boolean producer = action.startsWith("Put") || action.endsWith("full");
                String detail = action.startsWith("Wait") ? "Release the monitor and recheck on wakeup."
                        : producer ? "Signal waiting threads." : "Oldest item leaves first.";
                trace.accept(new Step(producer ? "Producer" : "Consumer", action, snapshot, detail, size));
                if (action.endsWith("empty")) empty.countDown();
                if (action.endsWith("full")) full.countDown();
            }
        };
        try (var workers = new Workers()) {
            workers.create("consumer", () -> {
                for (int expected = 1; expected <= 4; expected++) {
                    if (queue.take() != expected) throw new IllegalStateException("Out of order");
                    if (expected == 1) await(full);
                }
                return null;
            }).start();
            await(empty);
            workers.create("producer", () -> {
                for (int item = 1; item <= 4; item++) queue.put(item);
                return null;
            }).start();
            workers.finish();
        }
    }
}
