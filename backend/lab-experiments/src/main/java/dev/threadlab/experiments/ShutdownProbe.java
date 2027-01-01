package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;

/** Run only in the disposable child JVM. */
public final class ShutdownProbe {
    public static void main(String[] args) throws Exception {
        var ready = new CountDownLatch(1);
        Thread main = Thread.currentThread();
        Thread worker = new Thread(() -> {
            System.out.println("started");
            ready.countDown();
            try {
                main.join();
                Thread.sleep(200);
                System.out.println("finished");
            } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
            }
        });
        worker.setDaemon(Boolean.parseBoolean(args[0]));
        worker.start();
        ready.await();
        System.out.println("returning");
    }
}
