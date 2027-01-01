package dev.threadlab.experiments;

import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class WorkerPool {
    public static void run(Consumer<Step> trace) throws Exception {
        var running = new CountDownLatch(2);
        var release = new CountDownLatch(1);
        try (var pool = new TeachingPool(2, error -> { throw error; })) {
            for (int i = 1; i <= 2; i++) {
                String job = "Job " + i;
                pool.execute(() -> {
                    trace.accept(new Step(Thread.currentThread().getName(), "Start", job, "Hold both workers at a gate."));
                    running.countDown();
                    try {
                        await(release);
                    } catch (InterruptedException stop) {
                        Thread.currentThread().interrupt();
                    } catch (java.util.concurrent.TimeoutException timeout) {
                        throw new IllegalStateException(timeout);
                    }
                });
            }
            await(running);
            for (int i = 3; i <= 4; i++) {
                String job = "Job " + i;
                pool.execute(() -> trace.accept(new Step(Thread.currentThread().getName(), "Run", job, "A worker picked up another task.")));
                trace.accept(new Step("Queue", "Accept", job, "Both workers are occupied.", i - 2));
            }
            pool.shutdown();
            try {
                pool.execute(() -> {});
                throw new IllegalStateException("Accepted after shutdown");
            } catch (RejectedExecutionException expected) {
                trace.accept(new Step("Pool", "Reject", "Job 5", "Admission closed. Accepted jobs can still run."));
            }
            release.countDown();
            pool.join();
            trace.accept(new Step("Pool", "Joined", "Drained", "Both workers terminated after processing the queue."));
        }
    }
}
