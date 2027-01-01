package dev.threadlab.experiments;

import java.util.ArrayDeque;
import java.util.concurrent.RejectedExecutionException;

class BoundedBuffer<T> {
    private final ArrayDeque<T> items = new ArrayDeque<>();
    private final int capacity;
    private boolean closed;

    BoundedBuffer(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException();
        this.capacity = capacity;
    }

    // The queue lesson observes transitions while holding the monitor.
    void observe(String action, String snapshot, int size) {}

    synchronized void put(T item) throws InterruptedException {
        boolean announced = false;
        while (!closed && items.size() == capacity) {
            if (!announced) observe("Wait · full", items.toString(), items.size());
            announced = true;
            wait();
        }
        submit(item);
    }

    synchronized void submit(T item) {
        if (closed || items.size() == capacity) throw new RejectedExecutionException();
        items.addLast(item);
        observe("Put " + item, items.toString(), items.size());
        notifyAll();
    }

    synchronized T take() throws InterruptedException {
        boolean announced = false;
        while (!closed && items.isEmpty()) {
            if (!announced) observe("Wait · empty", items.toString(), 0);
            announced = true;
            wait();
        }
        if (items.isEmpty()) return null; // Closed and drained.
        T item = items.removeFirst();
        observe("Take " + item, items.toString(), items.size());
        notifyAll();
        return item;
    }

    synchronized int close(boolean discard) {
        closed = true;
        int dropped = discard ? items.size() : 0;
        if (discard) items.clear();
        notifyAll();
        return dropped;
    }
}
