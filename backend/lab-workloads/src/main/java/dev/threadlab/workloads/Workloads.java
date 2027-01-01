package dev.threadlab.workloads;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;

public final class Workloads {
    private Workloads() {}

    public record Result(int id, String digest) {}

    public static Callable<Result> digestTask(int id, byte[] input, int waitMillis) {
        return () -> {
            Thread.sleep(waitMillis);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input);
            return new Result(id, HexFormat.of().formatHex(digest));
        };
    }

    public static List<Callable<Result>> simulatedIo(int count, int waitMillis, long seed) {
        if (count < 1 || waitMillis < 0) {
            throw new IllegalArgumentException("Expected a positive count and a non-negative wait");
        }
        var random = new Random(seed);
        var tasks = new ArrayList<Callable<Result>>(count);
        for (int i = 0; i < count; i++) {
            byte[] input = new byte[1024];
            random.nextBytes(input);
            tasks.add(digestTask(i, input, waitMillis));
        }
        return List.copyOf(tasks);
    }
}
