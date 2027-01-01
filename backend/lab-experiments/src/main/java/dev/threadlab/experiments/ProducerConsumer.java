package dev.threadlab.experiments;

import java.util.ArrayDeque;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class ProducerConsumer {
    public static void run(Consumer<Step> trace) throws Exception {
        var empty = new CountDownLatch(1);
        var full = new CountDownLatch(1);
        class Buffer {
            final ArrayDeque<Integer> items = new ArrayDeque<>();
            static final int CAPACITY = 2;

            synchronized void put(int item) throws InterruptedException {
                boolean announced = false;
                while (items.size() == CAPACITY) {
                    if (!announced) {
                        announced = true;
                        full.countDown();
                        trace.accept(new Step("Producer", "Wait · full", items.toString(), "Release the monitor until space opens.", items.size()));
                    }
                    wait();
                }
                items.addLast(item);
                trace.accept(new Step("Producer", "Put " + item, items.toString(), "Signal the single consumer.", items.size()));
                notify(); // Only one other worker can be waiting in this demo.
            }

            synchronized int take() throws InterruptedException {
                boolean announced = false;
                while (items.isEmpty()) {
                    if (!announced) {
                        announced = true;
                        empty.countDown();
                        trace.accept(new Step("Consumer", "Wait · empty", items.toString(), "Release the monitor until data arrives.", 0));
                    }
                    wait();
                }
                int item = items.removeFirst();
                trace.accept(new Step("Consumer", "Take " + item, items.toString(), "Oldest item leaves first.", items.size()));
                notifyAll();
                return item;
            }
        }

        var queue = new Buffer();
        try (var workers = new Workers()) {
            workers.create("consumer", () -> {
                for (int expected = 1; expected <= 4; expected++) {
                    if (queue.take() != expected) throw new IllegalStateException("Out of order");
                    if (expected == 1) await(full);
                }
                return null;
            }).start();
            await(empty);
            workers.create("producer", () -> {
                for (int item = 1; item <= 4; item++) queue.put(item);
                return null;
            }).start();
            workers.finish();
        }
    }
}
