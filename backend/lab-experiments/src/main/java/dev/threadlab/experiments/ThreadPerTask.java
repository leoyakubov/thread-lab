package dev.threadlab.experiments;

import dev.threadlab.workloads.Workloads;
import java.lang.management.ManagementFactory;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class ThreadPerTask {
    public static void run(Consumer<Step> trace) throws Exception {
        var inputs = Workloads.simulatedIo(4, 40, 42);
        var results = new Workloads.Result[inputs.size()];
        var threads = new Thread[inputs.size()];
        var start = new CountDownLatch(1);
        var bean = ManagementFactory.getThreadMXBean();
        var allocation = bean instanceof com.sun.management.ThreadMXBean mx
                && mx.isThreadAllocatedMemorySupported() && mx.isThreadAllocatedMemoryEnabled() ? mx : null;
        try (var workers = new Workers()) {
            for (int i = 0; i < inputs.size(); i++) {
                int task = i;
                long before = allocation == null ? -1 : allocation.getCurrentThreadAllocatedBytes();
                long begin = System.nanoTime();
                threads[i] = workers.create("file-" + i, () -> {
                    await(start);
                    results[task] = inputs.get(task).call();
                    return null;
                });
                threads[i].start();
                double micros = (System.nanoTime() - begin) / 1000.0;
                long bytes = allocation == null ? -1 : allocation.getCurrentThreadAllocatedBytes() - before;
                trace.accept(new Step(threads[i].getName(), "Create + start", Math.round(micros) + " µs",
                        bytes < 0 ? "Caller allocation unavailable." : bytes + " B allocated by the caller.", micros));
            }
            start.countDown();
            workers.finish();
            for (int i = 0; i < results.length; i++) {
                if (results[i].id() != i) throw new IllegalStateException("Wrong input");
                trace.accept(new Step(threads[i].getName(), "SHA-256 prefix", results[i].digest().substring(0, 10),
                        "Thread #" + threads[i].threadId() + " processed input " + i + "."));
            }
        }
    }
}
