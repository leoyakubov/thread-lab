package dev.threadlab.runner;

import dev.threadlab.core.Execution;
import dev.threadlab.workloads.Workloads;
import dev.threadlab.workloads.Workloads.Result;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

public final class FirstExperiment {
    private FirstExperiment() {}

    public static void main(String[] args) throws Exception {
        int count, workers, waitMillis;
        try {
            count = args.length > 0 ? Integer.parseInt(args[0]) : 20;
            workers = args.length > 1 ? Integer.parseInt(args[1]) : 4;
            waitMillis = args.length > 2 ? Integer.parseInt(args[2]) : 200;
            if (args.length > 3 || count < 1 || count > 100_000 || workers < 1
                    || workers > 256 || waitMillis < 0 || waitMillis > 60_000) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException invalid) {
            System.err.println("Usage: thread-lab [tasks 1..100000] [workers 1..256] [waitMs 0..60000]");
            System.exit(2);
            return;
        }

        var tasks = Workloads.simulatedIo(count, waitMillis, 42);
        System.out.printf("ThreadLab | tasks=%d workers=%d wait=%d ms seed=42%n", count, workers, waitMillis);
        System.out.printf("%-16s %12s %12s%n", "Strategy", "Elapsed (ms)", "Tasks/s");
        var baseline = measure("Sequential", () -> Execution.sequential(tasks));
        var parallel = measure("Fixed pool", () -> Execution.fixedPool(tasks, workers));
        if (!baseline.equals(parallel)) {
            throw new IllegalStateException("The fixed pool returned different task results");
        }
        System.out.printf("Verified %d task IDs and digests.%n", count);
    }

    private static List<Result> measure(String strategy, Callable<List<Result>> run) throws Exception {
        long start = System.nanoTime();
        var results = run.call();
        long elapsed = System.nanoTime() - start;
        System.out.printf(Locale.ROOT, "%-16s %12.2f %12.2f%n",
                strategy, elapsed / 1e6, results.size() * 1e9 / elapsed);
        return results;
    }
}
