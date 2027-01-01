package dev.threadlab.experiments;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class ReleaseAcquire {
    private int payload;
    private boolean ready;

    public static void run(Consumer<Step> trace) throws Exception {
        var box = new ReleaseAcquire();
        VarHandle flag = MethodHandles.lookup().findVarHandle(ReleaseAcquire.class, "ready", boolean.class);
        var started = new CountDownLatch(1);
        int[] result = {-1};
        try (var workers = new Workers()) {
            workers.create("receiver", () -> {
                started.countDown();
                for (int i = 0; i < 2_000_000; i++) {
                    if ((boolean) flag.getAcquire(box)) {
                        result[0] = box.payload;
                        break;
                    }
                    Thread.onSpinWait();
                }
                return null;
            }).start();
            await(started);
            box.payload = 42;
            flag.setRelease(box, true);
            workers.finish();
        }
        // Reconstruct the protocol after join to avoid logging in the handoff.
        boolean seen = result[0] != -1;
        trace.accept(new Step("Sender", "Payload", "" + box.payload, "Plain store before release."));
        trace.accept(new Step("Sender", "Release", "true", "Publish the preceding write."));
        trace.accept(new Step("Receiver", "Acquire", seen ? "true" : "Limit", "Only a matching read completes the handoff."));
        trace.accept(new Step("Receiver", "Read", seen ? "" + result[0] : "Skipped", "Read only on success."));
        trace.accept(new Step("Parent", "Join", seen ? "Received" : "Retry", "Protocol view reconstructed after join."));
    }
}
