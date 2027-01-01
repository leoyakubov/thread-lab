package dev.threadlab.api;

import dev.threadlab.experiments.EventPipe;
import dev.threadlab.experiments.ExperimentWorker;
import dev.threadlab.workloads.Workloads.Plan;
import java.io.*;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class WorkerProcess {
    private final String classpath;
    private final Duration timeout;

    WorkerProcess(WorkerClasspath classpath, Duration timeout) {
        this.classpath = classpath.value();
        this.timeout = timeout;
    }

    @FunctionalInterface
    interface Request {
        void write(DataOutputStream output) throws IOException;
    }

    static Request lesson(String slug) {
        return out -> {
            out.writeUTF("lesson");
            out.writeUTF(slug);
        };
    }

    static Request batch(int tasks, int workers, Plan plan, int sizeKiB, List<byte[]> images) {
        return out -> {
            out.writeUTF(images.isEmpty() ? "generated" : "images");
            out.writeInt(tasks);
            out.writeInt(workers);
            out.writeUTF(plan.profile().name());
            out.writeInt(plan.waitMs());
            out.writeInt(plan.intensity());
            out.writeInt(sizeKiB);
            for (var bytes : images) {
                out.writeInt(bytes.length);
                out.write(bytes);
            }
        };
    }

    Map<String, Object> run(Request request, Consumer<Process> started,
                            Consumer<Map<String, Object>> events) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var builder = new ProcessBuilder(java, "-Xms8m", "-Xmx32m", "-XX:+UseSerialGC",
                "-XX:ActiveProcessorCount=2", "-XX:+ExitOnOutOfMemoryError",
                "-cp", classpath, ExperimentWorker.class.getName());
        builder.environment().clear();
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process worker = builder.start();
        // A process pipe can block despite Thread.interrupt(). Supervise it from another thread.
        var exchange = new FutureTask<>(() -> communicate(worker, request, events));
        try {
            long deadline = System.nanoTime() + timeout.toNanos();
            started.accept(worker);
            Thread.startVirtualThread(exchange);
            var result = exchange.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
            if (!worker.waitFor(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                throw new TimeoutException("Worker did not exit");
            }
            if (worker.exitValue() != 0) throw new IOException("Worker failed");
            return result;
        } finally {
            exchange.cancel(true);
            if (worker.isAlive()) {
                // Give a worker holding a nested probe time to run its shutdown hook.
                worker.destroy();
                try {
                    worker.waitFor(750, TimeUnit.MILLISECONDS);
                } finally {
                    if (worker.isAlive()) worker.destroyForcibly().onExit().join();
                }
            }
        }
    }

    private static Map<String, Object> communicate(Process worker, Request request,
                                                   Consumer<Map<String, Object>> events) throws IOException {
        try (var out = new DataOutputStream(new BufferedOutputStream(worker.getOutputStream()))) {
            request.write(out);
        }
        try (var in = new DataInputStream(new BufferedInputStream(worker.getInputStream()))) {
            for (int i = 0; i < 53; i++) {
                var event = EventPipe.read(in);
                if ("verified".equals(event.get("type"))) return event;
                events.accept(event);
            }
            throw new IOException("Too many events");
        }
    }
}
