package dev.threadlab.experiments;

import java.io.*;
import java.util.ArrayList;
import java.util.Map;
import static dev.threadlab.experiments.ExperimentWorker.*;

/** A closed set of worker messages. Each UTF field has a two-byte length prefix. */
public final class EventPipe {
    static void write(DataOutputStream out, Object event) throws IOException {
        switch (event) {
            case Phase p -> {
                out.writeUTF("phase");
                out.writeUTF(p.name());
            }
            case Timing t -> {
                out.writeUTF("timing");
                out.writeUTF(t.phase());
                out.writeDouble(t.ms());
            }
            case Task t -> {
                out.writeUTF("task");
                out.writeUTF(t.phase());
                out.writeInt(t.id());
                out.writeUTF(t.thread());
                out.writeDouble(t.startMs());
                out.writeDouble(t.computeStartMs());
                out.writeDouble(t.computeEndMs());
                out.writeDouble(t.endMs());
            }
            case ClassicLabs.Step s -> {
                out.writeUTF("step");
                out.writeUTF(s.actor());
                out.writeUTF(s.action());
                out.writeUTF(s.value());
                out.writeUTF(s.detail());
                out.writeDouble(s.amount());
            }
            case RunVsStart.Observation p -> {
                out.writeUTF("call");
                out.writeUTF(p.step());
                out.writeUTF(p.thread());
                out.writeLong(p.threadId());
                out.writeUTF(p.workerState() == null ? "" : p.workerState().name());
            }
            case ThreadLifecycle.Snapshot p -> {
                out.writeUTF("state");
                out.writeUTF(p.thread());
                out.writeLong(p.threadId());
                out.writeUTF(p.workerState().name());
            }
            case SleepAndJoin.Timing t -> {
                out.writeUTF("sleep");
                out.writeUTF(t.phase());
                out.writeUTF(t.worker());
                out.writeInt(t.delayMs());
                out.writeDouble(t.launchMs());
                out.writeDouble(t.sleepStartMs());
                out.writeDouble(t.sleepEndMs());
                out.writeDouble(t.joinStartMs());
                out.writeDouble(t.joinEndMs());
            }
            case Verified result -> {
                out.writeUTF("verified");
                out.writeInt(result.digests().size());
                for (String digest : result.digests()) out.writeUTF(digest);
            }
            default -> throw new IOException("Unknown event");
        }
        out.flush();
    }

    public static Map<String, Object> read(DataInputStream in) throws IOException {
        return switch (in.readUTF()) {
            case "phase" -> Map.of("type", "phase", "phase", in.readUTF());
            case "timing" -> Map.of("type", "timing", "phase", in.readUTF(), "ms", in.readDouble());
            case "task" -> Map.of("type", "task", "phase", in.readUTF(), "task", in.readInt(),
                    "thread", in.readUTF(), "startMs", in.readDouble(), "computeStartMs", in.readDouble(),
                    "computeEndMs", in.readDouble(), "endMs", in.readDouble());
            case "step" -> observation(new ClassicLabs.Step(in.readUTF(), in.readUTF(), in.readUTF(),
                    in.readUTF(), in.readDouble()));
            case "call" -> {
                String step = in.readUTF(), thread = in.readUTF();
                long id = in.readLong();
                String state = in.readUTF();
                yield observation(new RunVsStart.Observation(step, thread, id,
                        state.isEmpty() ? null : Thread.State.valueOf(state)));
            }
            case "state" -> observation(new ThreadLifecycle.Snapshot(in.readUTF(), in.readLong(),
                    Thread.State.valueOf(in.readUTF())));
            case "sleep" -> observation(new SleepAndJoin.Timing(in.readUTF(), in.readUTF(), in.readInt(),
                    in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble()));
            case "verified" -> {
                int count = in.readInt();
                if (count < 0 || count > 24) throw new IOException("Invalid result count");
                if (count == 0) yield Map.of("type", "verified");
                var digests = new ArrayList<String>();
                for (int i = 0; i < count; i++) digests.add(in.readUTF());
                yield Map.of("type", "verified", "count", count, "digest", digests.getFirst(), "digests", digests);
            }
            default -> throw new IOException("Unknown event");
        };
    }

    private static Map<String, Object> observation(Object point) {
        return Map.of("type", "observation", "point", point);
    }
}
