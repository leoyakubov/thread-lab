package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import static java.lang.Thread.State.*;

/** Six selected JVM snapshots of one platform thread, not a complete scheduler log. */
public final class ThreadLifecycle {
    private ThreadLifecycle() {}

    public record Snapshot(String thread, long threadId, Thread.State workerState) {
        static Snapshot of(Thread thread) {
            return new Snapshot(thread.getName(), thread.threadId(), thread.getState());
        }
    }

    public static void observe(Consumer<Snapshot> trace) throws InterruptedException, TimeoutException {
        Object monitor = new Object();
        var ready = new CountDownLatch(1);
        var running = new Snapshot[1];
        var resume = new CountDownLatch(1);
        var finish = new CountDownLatch(1);
        Thread worker = new Thread(() -> {
            running[0] = Snapshot.of(Thread.currentThread());
            ready.countDown();
            synchronized (monitor) {
                // The observer holds this monitor until it sees BLOCKED.
            }
            try {
                resume.await();
                finish.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException cancelled) {
                Thread.currentThread().interrupt();
            }
        }, "lifecycle-1");

        try {
            trace.accept(Snapshot.of(worker));
            synchronized (monitor) {
                worker.start();
                if (!ready.await(3, TimeUnit.SECONDS)) throw new TimeoutException("Worker did not start");
                trace.accept(running[0]);
                trace.accept(awaitState(worker, BLOCKED));
            }
            trace.accept(awaitState(worker, WAITING));
            resume.countDown();
            trace.accept(awaitState(worker, TIMED_WAITING));
            finish.countDown();
            worker.join(3000);
            if (worker.isAlive()) throw new TimeoutException("Worker did not exit");
            trace.accept(Snapshot.of(worker));
        } finally {
            if (worker.isAlive()) {
                worker.interrupt();
                resume.countDown();
                finish.countDown();
                worker.join(3000);
            }
        }
    }

    private static Snapshot awaitState(Thread worker, Thread.State expected)
            throws InterruptedException, TimeoutException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() - deadline < 0) {
            Snapshot snapshot = Snapshot.of(worker);
            if (snapshot.workerState() == expected) return snapshot;
            if (!worker.isAlive()) break;
            Thread.sleep(1);
        }
        throw new TimeoutException("Missed " + expected);
    }

    public static void main(String[] args) throws Exception {
        observe(System.out::println);
    }
}
