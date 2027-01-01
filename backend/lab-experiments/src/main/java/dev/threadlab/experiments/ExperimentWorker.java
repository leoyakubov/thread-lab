package dev.threadlab.experiments;

import dev.threadlab.core.Execution;
import dev.threadlab.workloads.Workloads;
import dev.threadlab.workloads.Workloads.Result;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.function.Consumer;

/** One predefined experiment per JVM. Standard output is reserved for the event pipe. */
public final class ExperimentWorker {
    public static boolean supports(String lesson) {
        return switch (lesson) {
            case "run-vs-start", "thread-lifecycle", "sleep-and-join" -> true;
            default -> ClassicLabs.LESSONS.containsKey(lesson);
        };
    }

    public static void main(String[] args) throws Exception {
        // Backstop if the supervising API disappears during a run.
        Thread.ofPlatform().daemon().name("worker-deadline").start(() -> {
            try {
                Thread.sleep(30_000);
                System.exit(3);
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
            }
        });
        var input = new DataInputStream(new BufferedInputStream(System.in));
        var output = new DataOutputStream(new BufferedOutputStream(System.out));
        // Keep serialization and pipe writes off the measured workers.
        var events = new ArrayBlockingQueue<Object>(54);
        Thread writer = Thread.ofPlatform().daemon().start(() -> {
            try {
                while (true) {
                    Object event = events.take();
                    EventPipe.write(output, event);
                    if (event instanceof Verified) return;
                }
            } catch (Exception failed) {
                Runtime.getRuntime().halt(2);
            }
        });
        String kind = input.readUTF();
        Verified result;
        if (kind.equals("lesson")) {
            String slug = input.readUTF();
            if (!supports(slug)) throw new IllegalArgumentException();
            switch (slug) {
                case "run-vs-start" -> RunVsStart.compare(events::add);
                case "thread-lifecycle" -> ThreadLifecycle.observe(events::add);
                case "sleep-and-join" -> SleepAndJoin.compare(events::add);
                default -> ClassicLabs.LESSONS.get(slug).run(events::add);
            }
            result = new Verified(List.of());
        } else {
            int count = input.readInt(), workers = input.readInt(), delay = input.readInt();
            if (count < 1 || count > 24 || workers < 1 || workers > 8 || delay < 10 || delay > 500) {
                throw new IllegalArgumentException();
            }
            var tasks = switch (kind) {
                case "generated" -> Workloads.simulatedIo(count, delay, 42);
                case "images" -> images(input, count, delay);
                default -> throw new IllegalArgumentException();
            };
            var baseline = measure("sequential", tasks, workers, events::add);
            var pool = measure("pool", tasks, workers, events::add);
            if (!baseline.equals(pool)) throw new IllegalStateException("Digest mismatch");
            result = new Verified(pool.stream().map(Result::digest).toList());
        }
        events.add(result);
        writer.join();
    }

    private static List<Callable<Result>> images(DataInputStream in, int count, int delay) throws IOException {
        if (count > 8) throw new IOException("Too many images");
        int remaining = 4 * 1024 * 1024;
        var tasks = new ArrayList<Callable<Result>>();
        for (int i = 0; i < count; i++) {
            int size = in.readInt();
            if (size < 1 || size > 1024 * 1024 || size > remaining) throw new IOException("Invalid image size");
            remaining -= size;
            byte[] bytes = new byte[size];
            in.readFully(bytes);
            tasks.add(Workloads.digestTask(i, bytes, delay));
        }
        return tasks;
    }

    record Phase(String name) {}
    record Task(String phase, int id, String thread, double startMs, double endMs) {}
    record Timing(String phase, double ms) {}
    record Verified(List<String> digests) {}

    private static List<Result> measure(String phase, List<Callable<Result>> tasks, int workers,
                                        Consumer<Object> events) throws Exception {
        events.accept(new Phase(phase));
        long start = System.nanoTime();
        var observed = tasks.stream().<Callable<Result>>map(task -> () -> {
            long begin = System.nanoTime();
            Result result = task.call();
            events.accept(new Task(phase, result.id(), Thread.currentThread().getName(),
                    (begin - start) / 1e6, (System.nanoTime() - start) / 1e6));
            return result;
        }).toList();
        var results = phase.equals("sequential")
                ? Execution.sequential(observed)
                : Execution.fixedPool(observed, workers);
        events.accept(new Timing(phase, (System.nanoTime() - start) / 1e6));
        return results;
    }
}
