package dev.threadlab.experiments;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class SafePublication {
    record Job(int version, List<String> files) {
        Job { files = List.copyOf(files); }
    }
    private volatile Job current;

    public static void run(Consumer<Step> trace) throws Exception {
        var board = new SafePublication();
        var source = new ArrayList<>(List.of("a"));
        var captured = new CountDownLatch(1);
        var changed = new CountDownLatch(1);
        try (var workers = new Workers()) {
            workers.create("reader", () -> {
                Job first;
                long deadline = System.nanoTime() + 1_000_000_000L;
                while ((first = board.current) == null) {
                    if (System.nanoTime() - deadline >= 0) throw new IllegalStateException("No snapshot");
                    Thread.onSpinWait();
                }
                trace.accept(new Step("Reader", "Capture v" + first.version(), first.files().toString(), "Keep one local reference."));
                captured.countDown();
                await(changed);
                trace.accept(new Step("Reader", "Held v" + first.version(), first.files().toString(), "The earlier copy stays stable."));
                Job next = board.current;
                trace.accept(new Step("Reader", "Reload v" + next.version(), next.files().toString(), "A fresh read selects the new version."));
                return null;
            }).start();
            Job one = new Job(1, source);
            trace.accept(new Step("Writer", "Build v1", one.files().toString(), "Freeze the list before publishing."));
            board.current = one;
            await(captured);
            source.add("b");
            trace.accept(new Step("Writer", "Edit source", source.toString(), "Only the builder changes."));
            board.current = new Job(2, source);
            trace.accept(new Step("Writer", "Publish v2", board.current.files().toString(), "Replace the reference in one write."));
            changed.countDown();
            workers.finish();
        }
    }
}
