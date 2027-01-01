package dev.threadlab.experiments;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class RaceConditions {
    public static void run(Consumer<Step> trace) throws Exception {
        int[] progress = {0};
        var bothRead = new CountDownLatch(2);
        var firstWrite = new CountDownLatch(1);
        try (var workers = new Workers()) {
            for (String name : new String[]{"A", "B"}) {
                workers.create(name, () -> {
                    int snapshot = progress[0];
                    trace.accept(new Step(name, "Read", "" + snapshot, "Keep a local copy.", snapshot));
                    bothRead.countDown();
                    await(bothRead);
                    if (name.equals("B")) await(firstWrite);
                    progress[0] = snapshot + 1;
                    trace.accept(new Step(name, "Write", "" + progress[0],
                            name.equals("A") ? "Publish the first increment." : "Overwrite A using B’s stale copy.", progress[0]));
                    firstWrite.countDown();
                    return null;
                }).start();
            }
            workers.finish();
            trace.accept(new Step("Caller", "Final count", "" + progress[0], "Two updates attempted.", progress[0]));
        }
    }
}
