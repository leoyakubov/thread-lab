package dev.threadlab.workloads;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;

public final class Workloads {
    private Workloads() {}

    public enum Profile { IO, CPU, MIXED }

    /** Total artificial wait per task. Mixed splits this budget between input and output. */
    public record Plan(Profile profile, int waitMs, int intensity) {
        public Plan {
            if (profile == null || waitMs < 0 || waitMs > 60_000
                    || (profile == Profile.CPU && waitMs != 0)
                    || (profile == Profile.MIXED && waitMs < 2)
                    || (profile == Profile.IO ? intensity != 0 : intensity < 1 || intensity > 10)) {
                throw new IllegalArgumentException("Inconsistent workload settings");
            }
        }

        public int readMs() { return profile == Profile.MIXED ? waitMs / 2 : waitMs; }
        public int writeMs() { return waitMs - readMs(); }
        public int rounds() { return intensity * 100; }

        public void validateWeb(int tasks, int workers, int sizeKiB) {
            int maxWait = profile == Profile.MIXED ? 300 : 500;
            if (tasks < 1 || tasks > 24 || workers < 1 || workers > 8
                    || sizeKiB < 1 || sizeKiB > 128 || waitMs > maxWait
                    || (profile != Profile.CPU && waitMs < 10)) {
                throw new IllegalArgumentException("Outside public workload limits");
            }
        }
    }

    // Timings vary by execution. Only deterministic fields participate in verification.
    public record Result(int id, String digest, String workDigest) {}
    public record Sample(Result result, long computeStart, long computeEnd) {}

    public static Callable<Sample> task(int id, byte[] input, Plan plan) {
        return () -> {
            if (plan.readMs() > 0) Thread.sleep(plan.readMs());
            long start = System.nanoTime();
            var sha = MessageDigest.getInstance("SHA-256");
            byte[] original = sha.digest(input);
            byte[] value = original;
            // Fixed work per intensity step even for multi-megabyte batches.
            if (plan.rounds() > 0) {
                byte[] block = new byte[4096];
                System.arraycopy(input, 0, block, 0, Math.min(block.length, input.length));
                for (int i = 0; i < plan.rounds(); i++) {
                    if (Thread.interrupted()) throw new InterruptedException();
                    sha.update(value);
                    value = sha.digest(block);
                }
            }
            var result = new Result(id, HexFormat.of().formatHex(original), HexFormat.of().formatHex(value));
            long end = System.nanoTime();
            if (plan.writeMs() > 0) Thread.sleep(plan.writeMs());
            return new Sample(result, start, end);
        };
    }

    public static List<Callable<Sample>> generated(int count, int sizeKiB, long seed, Plan plan) {
        if (count < 1 || sizeKiB < 1 || sizeKiB > 128) throw new IllegalArgumentException();
        var random = new Random(seed);
        var tasks = new ArrayList<Callable<Sample>>(count);
        for (int i = 0; i < count; i++) {
            byte[] input = new byte[sizeKiB * 1024];
            random.nextBytes(input);
            tasks.add(task(i, input, plan));
        }
        return List.copyOf(tasks);
    }

    public static List<Callable<Result>> simulatedIo(int count, int waitMillis, long seed) {
        return generated(count, 1, seed, new Plan(Profile.IO, waitMillis, 0)).stream()
                .<Callable<Result>>map(task -> () -> task.call().result()).toList();
    }
}
