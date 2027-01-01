package dev.threadlab.experiments;

import java.util.function.Consumer;

/** A platform thread can be called directly before its one legal start. */
public final class RunVsStart {
    private RunVsStart() {}

    public record Observation(String step, String thread, long threadId, Thread.State workerState) {}

    public static void compare(Consumer<Observation> trace) throws InterruptedException {
        Thread caller = Thread.currentThread();
        Runnable task = () -> {
            Thread current = Thread.currentThread();
            trace.accept(new Observation("task", current.getName(), current.threadId(), null));
        };
        Thread worker = new Thread(task, "worker-1");
        trace.accept(new Observation("created", caller.getName(), caller.threadId(), worker.getState()));

        worker.run();
        trace.accept(new Observation("beforeStart", caller.getName(), caller.threadId(), worker.getState()));

        worker.start();
        worker.join();
        trace.accept(new Observation("joined", caller.getName(), caller.threadId(), worker.getState()));
    }

    public static void main(String[] args) throws InterruptedException {
        compare(System.out::println);
    }
}
