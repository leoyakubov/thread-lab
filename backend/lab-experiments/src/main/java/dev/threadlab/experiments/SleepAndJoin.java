package dev.threadlab.experiments;

import java.util.function.Consumer;

/** Compare the same three sleeps with two placements of the caller's join. */
public final class SleepAndJoin {
    private SleepAndJoin() {}

    public record Timing(String phase, String worker, int delayMs, double launchMs,
                         double sleepStartMs, double sleepEndMs, double joinStartMs, double joinEndMs) {}

    public static void compare(Consumer<Timing> trace) throws InterruptedException {
        batch(true, trace);
        batch(false, trace);
    }

    private static void batch(boolean joinImmediately, Consumer<Timing> trace) throws InterruptedException {
        int[] delays = {300, 200, 100};
        Thread[] workers = new Thread[delays.length];
        double[] launched = new double[delays.length];
        double[] asleep = new double[delays.length];
        double[] awake = new double[delays.length];
        long zero = System.nanoTime();
        try {
            for (int i = 0; i < workers.length; i++) {
                int task = i;
                workers[i] = new Thread(() -> {
                    try {
                        asleep[task] = elapsed(zero);
                        Thread.sleep(delays[task]);
                        awake[task] = elapsed(zero);
                    } catch (InterruptedException cancelled) {
                        Thread.currentThread().interrupt();
                    }
                }, "worker-" + (i + 1));
                launched[i] = elapsed(zero);
                workers[i].start();
                if (joinImmediately) {
                    double before = elapsed(zero);
                    workers[i].join();
                    trace.accept(new Timing("immediate", workers[i].getName(), delays[i], launched[i],
                            asleep[i], awake[i], before, elapsed(zero)));
                }
            }
            if (!joinImmediately) {
                for (int i = 0; i < workers.length; i++) {
                    double before = elapsed(zero);
                    workers[i].join();
                    trace.accept(new Timing("batch", workers[i].getName(), delays[i], launched[i],
                            asleep[i], awake[i], before, elapsed(zero)));
                }
            }
        } finally {
            for (Thread worker : workers) {
                if (worker != null && worker.isAlive()) worker.interrupt();
            }
            for (Thread worker : workers) {
                if (worker != null && worker.isAlive()) worker.join();
            }
        }
    }

    private static double elapsed(long zero) {
        return (System.nanoTime() - zero) / 1_000_000.0;
    }

    public static void main(String[] args) throws InterruptedException {
        compare(System.out::println);
    }
}
