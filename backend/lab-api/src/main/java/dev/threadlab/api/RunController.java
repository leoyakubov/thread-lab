package dev.threadlab.api;

import dev.threadlab.core.Execution;
import dev.threadlab.experiments.ClassicLabs;
import dev.threadlab.experiments.RunVsStart;
import dev.threadlab.experiments.SleepAndJoin;
import dev.threadlab.experiments.ThreadLifecycle;
import dev.threadlab.workloads.Workloads;
import dev.threadlab.workloads.Workloads.Result;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@CrossOrigin(origins = "${app.frontend-origin:https://thread-lab.pages.dev}")
@RequestMapping("/api")
public class RunController {
    private final Semaphore slots = new Semaphore(2);
    private final Map<UUID, Thread> active = new ConcurrentHashMap<>();

    record Settings(int tasks, int workers, int waitMs) {
        void validate() {
            if (tasks < 1 || tasks > 24 || workers < 1 || workers > 8 || waitMs < 10 || waitMs > 500) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
        }
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("java", Runtime.version().feature(), "active", active.size());
    }

    @DeleteMapping("/runs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable("id") UUID id) {
        Thread thread = active.get(id);
        if (thread != null) thread.interrupt();
    }

    @PostMapping(value = "/runs", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter start(@RequestBody Settings settings) {
        settings.validate();
        return compareBatch(settings, Workloads.simulatedIo(settings.tasks(), settings.waitMs(), 42));
    }

    @PostMapping(value = "/runs/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter images(@RequestParam("files") List<MultipartFile> files,
                             @RequestParam("workers") int workers, @RequestParam("waitMs") int waitMs) {
        var settings = new Settings(files.size(), workers, waitMs);
        settings.validate();
        return compareBatch(settings, ImageBatch.tasks(files, waitMs));
    }

    private SseEmitter compareBatch(Settings settings, List<Callable<Result>> tasks) {
        return stream(events -> {
            var baseline = measure("sequential", tasks, settings, events);
            var pool = measure("pool", tasks, settings, events);
            if (!baseline.equals(pool)) throw new IllegalStateException("Digest mismatch");
            events.add(Map.of("type", "verified", "count", pool.size(), "digest", pool.getFirst().digest(),
                    "digests", pool.stream().map(Result::digest).toList()));
        });
    }

    @PostMapping(value = "/experiments/run-vs-start", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter compare() {
        return stream(events -> {
            RunVsStart.compare(point -> events.add(Map.of("type", "observation", "point", point)));
            events.add(Map.of("type", "verified"));
        });
    }

    @PostMapping(value = "/experiments/thread-lifecycle", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter lifecycle() {
        return stream(events -> {
            ThreadLifecycle.observe(point -> events.add(Map.of("type", "observation", "point", point)));
            events.add(Map.of("type", "verified"));
        });
    }

    @PostMapping(value = "/experiments/sleep-and-join", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sleepAndJoin() {
        return stream(events -> {
            SleepAndJoin.compare(point -> events.add(Map.of("type", "observation", "point", point)));
            events.add(Map.of("type", "verified"));
        });
    }

    @PostMapping(value = "/experiments/{lesson}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter classic(@PathVariable("lesson") String lesson) {
        var scenario = ClassicLabs.LESSONS.get(lesson);
        if (scenario == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return stream(events -> {
            scenario.run(point -> events.add(Map.of("type", "observation", "point", point)));
            events.add(Map.of("type", "verified"));
        });
    }

    @FunctionalInterface
    private interface Experiment {
        void run(BlockingQueue<Map<String, Object>> events) throws Exception;
    }

    private SseEmitter stream(Experiment experiment) {
        if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        var id = UUID.randomUUID();
        var stream = new SseEmitter(30_000L);
        // Size for the largest scenario (24 tasks per strategy plus six control events).
        var events = new ArrayBlockingQueue<Map<String, Object>>(2 * 24 + 6);
        Thread runner = Thread.ofPlatform().name("demo-" + id.toString().substring(0, 8)).unstarted(() -> {
            try {
                events.add(Map.of("type", "start", "id", id, "java", Runtime.version().feature()));
                experiment.run(events);
            } catch (InterruptedException cancelled) {
                events.add(Map.of("type", "cancelled"));
                Thread.currentThread().interrupt();
            } catch (Exception failure) {
                events.add(Map.of("type", "failed"));
            } finally {
                active.remove(id);
                slots.release();
            }
        });
        active.put(id, runner);
        stream.onTimeout(runner::interrupt);
        stream.onError(error -> runner.interrupt());
        stream.onCompletion(runner::interrupt);
        runner.start();
        // Keep socket writes off measured workers. A run can never produce more than 54 events.
        Thread.startVirtualThread(() -> {
            try {
                while (true) {
                    var event = events.poll(30, TimeUnit.SECONDS);
                    if (event == null) break;
                    stream.send(event);
                    if (List.of("verified", "cancelled", "failed").contains(event.get("type"))) break;
                }
                stream.complete();
            } catch (IOException | IllegalStateException disconnected) {
                runner.interrupt();
            } catch (InterruptedException interrupted) {
                runner.interrupt();
                Thread.currentThread().interrupt();
            }
        });
        return stream;
    }

    private List<Result> measure(String phase, List<Callable<Result>> tasks, Settings settings,
                                 BlockingQueue<Map<String, Object>> events) throws Exception {
        events.add(Map.of("type", "phase", "phase", phase));
        long start = System.nanoTime();
        var observed = tasks.stream().<Callable<Result>>map(task -> () -> {
            long begin = System.nanoTime();
            Result result = task.call();
            events.add(Map.of("type", "task", "phase", phase, "task", result.id(),
                    "thread", Thread.currentThread().getName(),
                    "startMs", (begin - start) / 1e6, "endMs", (System.nanoTime() - start) / 1e6));
            return result;
        }).toList();
        var results = phase.equals("sequential")
                ? Execution.sequential(observed)
                : Execution.fixedPool(observed, settings.workers());
        events.add(Map.of("type", "timing", "phase", phase, "ms", (System.nanoTime() - start) / 1e6));
        return results;
    }
}
