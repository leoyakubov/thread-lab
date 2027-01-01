package dev.threadlab.experiments;

import java.util.function.Consumer;
import static dev.threadlab.experiments.ClassicLabs.*;

public final class HappensBefore {
    private int input;
    private int output;

    public static void run(Consumer<Step> trace) throws Exception {
        var box = new HappensBefore();
        try (var workers = new Workers()) {
            Thread child = workers.create("calculator", () -> {
                int value = box.input;
                box.output = value * 2;
                trace.accept(new Step("Child", "Read input", "" + value, "The start edge carries the parent's write."));
                trace.accept(new Step("Child", "Write output", "" + box.output, "Recorded after the calculation."));
                return null;
            });
            box.input = 21;
            trace.accept(new Step("Parent", "Write input", "" + box.input, "Both fields are plain integers."));
            trace.accept(new Step("Parent", "Call start", "→ child", "All earlier parent actions precede child actions."));
            child.start();
            workers.finish();
            trace.accept(new Step("Parent", "After join", "" + box.output, "Termination was detected. The result is visible."));
        }
    }
}
