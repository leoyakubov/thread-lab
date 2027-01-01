package dev.threadlab.experiments;

import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class DaemonThreads {
    public static void run(Consumer<Step> trace) throws Exception {
        for (boolean daemon : new boolean[]{false, true}) {
            String kind = daemon ? "Daemon" : "Regular";
            var lines = ChildJvm.run(ShutdownProbe.class, daemon);
            if (!lines.contains("started") || !lines.contains("returning")) throw new IllegalStateException();
            trace.accept(new Step(kind, "Worker started", "running", "The worker waits for main to exit.", 1));
            trace.accept(new Step(kind, "Main returns", "exit", "Only the worker remains.", 2));
            boolean finished = lines.contains("finished");
            if (!daemon && !finished) throw new IllegalStateException();
            trace.accept(new Step(kind, "JVM exited", finished ? "finished" : "unfinished",
                    finished ? "The final marker was printed." : "No final marker was printed.", finished ? 3 : 2));
        }
    }
}
