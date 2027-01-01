package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class Interruption {
    public static void run(Consumer<Step> trace) throws Exception {
        var ready = new CountDownLatch(1);
        try (var workers = new Workers()) {
            Thread worker = workers.create("worker", () -> {
                Thread self = Thread.currentThread();
                trace.accept(new Step("Worker", "Before sleep", "" + self.isInterrupted(), "Initial interrupt flag"));
                ready.countDown();
                try {
                    Thread.sleep(3000);
                    throw new IllegalStateException("Missed interrupt");
                } catch (InterruptedException stop) {
                    trace.accept(new Step("Worker", "Caught exception", "" + self.isInterrupted(),
                            "InterruptedException clears the flag."));
                    self.interrupt();
                    trace.accept(new Step("Worker", "Restored status", "" + self.isInterrupted(),
                            "isInterrupted() reads the flag without clearing it.", 1));
                    trace.accept(new Step("Worker", "Thread.interrupted()", "" + Thread.interrupted(),
                            "Read and clear the current thread’s flag.", 1));
                    trace.accept(new Step("Worker", "Read again", "" + self.isInterrupted(),
                            "Restore the flag before returning to the caller."));
                    self.interrupt();
                }
                return null;
            });
            worker.start();
            await(ready);
            trace.accept(new Step("Caller", "interrupt()", "request", "Request cancellation at the sleep boundary."));
            worker.interrupt();
            workers.finish();
            trace.accept(new Step("Caller", "Joined worker", worker.getState().name(), "The worker chose to return."));
        }
    }
}
