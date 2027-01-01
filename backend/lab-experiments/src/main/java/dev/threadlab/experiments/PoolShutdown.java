package dev.threadlab.experiments;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class PoolShutdown {
    public static void run(Consumer<Step> trace) throws Exception {
        var running = new CountDownLatch(1);
        try (var pool = new TeachingPool(1, error ->
                trace.accept(new Step(Thread.currentThread().getName(), "Caught", error.getMessage(), "The worker survives a task exception.")))) {
            pool.execute(() -> { throw new IllegalArgumentException("Job 1"); });
            pool.execute(() -> {
                String name = Thread.currentThread().getName();
                trace.accept(new Step(name, "Waiting", "Job 2", "Same worker, next job."));
                running.countDown();
                try {
                    if (!new CountDownLatch(1).await(3, TimeUnit.SECONDS)) throw new AssertionError("Missing interrupt");
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    trace.accept(new Step(name, "Interrupted", "Job 2", "Restore the flag and return."));
                }
            });
            await(running);
            pool.execute(() -> { throw new AssertionError("Discarded task ran"); });
            trace.accept(new Step("Queue", "Accept", "Job 3", "One pending task.", 1));
            int dropped = pool.shutdownNow();
            trace.accept(new Step("Pool", "Discarded", "" + dropped, "Report pending work after requesting interruption.", dropped));
            pool.join();
            trace.accept(new Step("Pool", "Joined", "Stopped", "The active task cooperated with the interrupt."));
        }
    }
}
