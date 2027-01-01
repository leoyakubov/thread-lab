package dev.threadlab.core;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;

public final class Execution {
    private Execution() {}

    public static <T> List<T> sequential(List<Callable<T>> tasks) throws Exception {
        var results = new ArrayList<T>(tasks.size());
        for (var task : tasks) {
            results.add(task.call());
        }
        return results;
    }

    public static <T> List<T> fixedPool(List<Callable<T>> tasks, int workers)
            throws InterruptedException, ExecutionException {
        try (var executor = Executors.newFixedThreadPool(workers)) {
            // Submit the entire batch before waiting to avoid serializing the work.
            var futures = tasks.stream().map(executor::submit).toList();
            var results = new ArrayList<T>(tasks.size());
            try {
                for (var future : futures) {
                    results.add(future.get());
                }
            } catch (InterruptedException | ExecutionException failure) {
                futures.forEach(future -> future.cancel(true));
                throw failure;
            }
            return results;
        }
    }
}
