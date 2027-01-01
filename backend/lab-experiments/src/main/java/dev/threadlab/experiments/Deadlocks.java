package dev.threadlab.experiments;

import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class Deadlocks {
    public static void run(Consumer<Step> trace) throws Exception {
        if (!ChildJvm.run(LockProbe.class, false).contains("cycle")) throw new IllegalStateException();
        trace.accept(new Step("Left", "Holds A", "needs B", "Right owns the requested monitor.", 1));
        trace.accept(new Step("Right", "Holds B", "needs A", "Left owns the requested monitor.", 2));
        trace.accept(new Step("JVM", "Cycle detected", "2 blocked", "ThreadMXBean confirmed both lock owners.", 2));
        var ordered = ChildJvm.run(LockProbe.class, true);
        if (ordered.stream().filter("acquired"::equals).count() != 2 || !ordered.contains("joined")) {
            throw new IllegalStateException("Ordered run failed");
        }
        trace.accept(new Step("Both", "Same order", "A → B", "Both workers acquire A before B.", 1));
        trace.accept(new Step("JVM", "Both joined", "2 finished", "The second child exited normally.", 2));
    }
}
