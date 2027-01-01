package dev.threadlab.experiments;

import java.lang.management.ManagementFactory;
import java.util.concurrent.CountDownLatch;

/** Opposite lock order is confined to a disposable child JVM. */
public final class LockProbe {
    public static void main(String[] args) throws Exception {
        Object a = new Object();
        Object b = new Object();
        boolean ordered = Boolean.parseBoolean(args[0]);
        var firstLocks = new CountDownLatch(2);
        Thread left = Thread.ofPlatform().daemon().name("left").unstarted(() -> lock(a, b, ordered, firstLocks));
        Thread right = Thread.ofPlatform().daemon().name("right").unstarted(() ->
                lock(ordered ? a : b, ordered ? b : a, ordered, firstLocks));
        left.start();
        right.start();
        if (ordered) {
            left.join();
            right.join();
            System.out.println("joined");
        } else {
            var bean = ManagementFactory.getThreadMXBean();
            while (true) {
                long[] cycle = bean.findMonitorDeadlockedThreads();
                if (cycle != null && cycle.length == 2) {
                    var l = bean.getThreadInfo(left.threadId());
                    var r = bean.getThreadInfo(right.threadId());
                    if (l.getLockOwnerId() == right.threadId() && r.getLockOwnerId() == left.threadId()) {
                        System.out.println("cycle");
                        return;
                    }
                }
                Thread.sleep(10);
            }
        }
    }

    static void lock(Object first, Object second, boolean ordered, CountDownLatch firstLocks) {
        synchronized (first) {
            if (!ordered) {
                firstLocks.countDown();
                try {
                    firstLocks.await();
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            synchronized (second) {
                System.out.println("acquired");
            }
        }
    }
}
