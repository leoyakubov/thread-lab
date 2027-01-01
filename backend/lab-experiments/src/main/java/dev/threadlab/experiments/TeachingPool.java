package dev.threadlab.experiments;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

final class TeachingPool implements AutoCloseable {
    private final BoundedBuffer<Runnable> jobs = new BoundedBuffer<>(2);
    private final Workers workers = new Workers();
    private final List<Thread> threads = new ArrayList<>();

    TeachingPool(int size, Consumer<RuntimeException> failed) {
        for (int i = 1; i <= size; i++) {
            threads.add(workers.create("Worker " + i, () -> {
                try {
                    while (!Thread.currentThread().isInterrupted()) {
                        Runnable job = jobs.take();
                        if (job == null) break;
                        try {
                            job.run();
                        } catch (RuntimeException error) {
                            failed.accept(error);
                        }
                    }
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                }
                return null;
            }));
        }
        threads.forEach(Thread::start);
    }

    void execute(Runnable task) { jobs.submit(task); }
    void shutdown() { jobs.close(false); }
    int shutdownNow() {
        int dropped = jobs.close(true);
        threads.forEach(Thread::interrupt);
        return dropped;
    }

    void join() throws Exception { workers.finish(); }

    @Override public void close() throws InterruptedException {
        shutdownNow();
        workers.close();
    }
}
