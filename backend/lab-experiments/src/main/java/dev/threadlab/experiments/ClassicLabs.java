package dev.threadlab.experiments;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/** Fixed, bounded lessons shared by the CLI and the web adapter. */
public final class ClassicLabs {
    private ClassicLabs() {}

    public record Step(String actor, String action, String value, String detail, double amount) {
        public Step(String actor, String action, String value, String detail) {
            this(actor, action, value, detail, 0);
        }
    }

    @FunctionalInterface
    public interface Scenario {
        void run(Consumer<Step> trace) throws Exception;
    }

    public static final Map<String, Scenario> LESSONS;
    static {
        var lessons = new java.util.HashMap<String, Scenario>();
        lessons.putAll(Map.<String, Scenario>of(
            "interruption", Interruption::run,
            "daemon-threads", DaemonThreads::run,
            "thread-priorities", ThreadPriorities::run,
            "thread-per-task", ThreadPerTask::run,
            "race-conditions", RaceConditions::run,
            "synchronized", SynchronizedCounter::run,
            "lock-contention", LockContention::run,
            "deadlocks", Deadlocks::run,
            "producer-consumer", ProducerConsumer::run));
        lessons.putAll(Map.of(
            "stop-flag", StopFlag::run,
            "volatile-counter", VolatileCounter::run,
            "happens-before", HappensBefore::run,
            "store-buffering", StoreBuffering::run,
            "release-acquire", ReleaseAcquire::run,
            "safe-publication", SafePublication::run,
            "double-checked-locking", DoubleCheckedLocking::run,
            "worker-pool", WorkerPool::run,
            "pool-shutdown", PoolShutdown::run));
        LESSONS = Map.copyOf(lessons);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !LESSONS.containsKey(args[0])) {
            throw new IllegalArgumentException("Choose a lesson from " + LESSONS.keySet());
        }
        LESSONS.get(args[0]).run(System.out::println);
    }

    static void await(CountDownLatch gate) throws InterruptedException, TimeoutException {
        if (!gate.await(3, TimeUnit.SECONDS)) throw new TimeoutException("Gate did not open");
    }

    // Every worker belongs to one run. Propagate failures and clean up on cancellation.
    static final class Workers implements AutoCloseable {
        private final java.util.List<Thread> threads = new java.util.ArrayList<>();
        private final AtomicReference<Throwable> failure = new AtomicReference<>();

        Thread create(String name, Callable<Void> task) {
            Thread thread = Thread.ofPlatform().name(name).unstarted(() -> {
                try {
                    task.call();
                } catch (Throwable error) {
                    failure.compareAndSet(null, error);
                }
            });
            threads.add(thread);
            return thread;
        }

        void finish() throws Exception {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            for (Thread thread : threads) {
                if (!thread.join(Duration.ofNanos(Math.max(0, deadline - System.nanoTime())))) {
                    throw new TimeoutException("Worker deadline exceeded");
                }
            }
            if (failure.get() != null) throw new ExecutionException(failure.get());
        }

        @Override public void close() throws InterruptedException {
            for (Thread thread : threads) if (thread.isAlive()) thread.interrupt();
            for (Thread thread : threads) if (thread.isAlive()) thread.join(500);
        }
    }
}
