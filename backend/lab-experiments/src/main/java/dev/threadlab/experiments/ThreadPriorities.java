package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class ThreadPriorities {
    public static void run(Consumer<Step> trace) throws Exception {
        for (int round = 1; round <= 3; round++) {
            var ready = new CountDownLatch(3);
            var start = new CountDownLatch(1);
            var order = new java.util.ArrayList<Thread>();
            try (var workers = new Workers()) {
                for (int priority : new int[]{1, 5, 10}) {
                    Thread thread = workers.create("P" + priority, () -> {
                        ready.countDown();
                        await(start);
                        synchronized (order) {
                            order.add(Thread.currentThread());
                        }
                        return null;
                    });
                    thread.setPriority(priority);
                    thread.start();
                }
                await(ready);
                start.countDown();
                workers.finish();
                for (int i = 0; i < order.size(); i++) {
                    Thread t = order.get(i);
                    trace.accept(new Step("Round " + round, "Arrival " + (i + 1), t.getName(),
                            "Effective Java priority " + t.getPriority() + " at the shared recorder.", t.getPriority()));
                }
            }
        }
    }
}
