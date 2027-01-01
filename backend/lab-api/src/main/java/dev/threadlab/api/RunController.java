package dev.threadlab.api;

import dev.threadlab.experiments.ExperimentWorker;
import dev.threadlab.workloads.Workloads.Plan;
import dev.threadlab.workloads.Workloads.Profile;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Duration;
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
    private static final System.Logger LOG = System.getLogger(RunController.class.getName());
    private final Semaphore slots = new Semaphore(2);
    private final Map<UUID, Thread> active = new ConcurrentHashMap<>();

    private final WorkerProcess worker;

    RunController(WorkerClasspath classpath) {
        worker = new WorkerProcess(classpath, Duration.ofSeconds(28));
    }

    @PreDestroy
    void stopWorkers() {
        var running = List.copyOf(active.values());
        running.forEach(Thread::interrupt);
        for (Thread thread : running) {
            try {
                thread.join(1500);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    record Settings(int tasks, int workers, int waitMs, String profile, Integer intensity, Integer sizeKiB) {
        WorkerProcess.Request request(List<byte[]> images) {
            try {
                Profile mode = Profile.valueOf(profile == null ? "IO" : profile);
                int size = sizeKiB == null ? 1 : sizeKiB;
                var plan = new Plan(mode, waitMs, intensity == null ? (mode == Profile.IO ? 0 : 5) : intensity);
                plan.validateWeb(tasks, workers, size);
                return WorkerProcess.batch(tasks, workers, plan, size, images);
            } catch (IllegalArgumentException invalid) {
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
        return stream(settings.request(List.of()));
    }

    @PostMapping(value = "/runs/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter images(@RequestParam("files") List<MultipartFile> files,
                             @RequestParam("workers") int workers, @RequestParam("waitMs") int waitMs,
                             @RequestParam(value = "profile", required = false) String profile,
                             @RequestParam(value = "intensity", required = false) Integer intensity) {
        var settings = new Settings(files.size(), workers, waitMs, profile, intensity, 1);
        return stream(settings.request(ImageBatch.inputs(files)));
    }

    @PostMapping(value = "/experiments/{lesson}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter lesson(@PathVariable("lesson") String lesson) {
        if (!ExperimentWorker.supports(lesson)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return stream(WorkerProcess.lesson(lesson));
    }

    private SseEmitter stream(WorkerProcess.Request request) {
        if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        var id = UUID.randomUUID();
        var stream = new SseEmitter(30_000L);
        // Size for the largest scenario (24 tasks per strategy plus six control events).
        var events = new ArrayBlockingQueue<Map<String, Object>>(2 * 24 + 6);
        Thread runner = Thread.ofPlatform().name("demo-" + id.toString().substring(0, 8)).unstarted(() -> {
            try {
                var verified = worker.run(request, process ->
                        events.add(Map.of("type", "start", "id", id, "java", Runtime.version().feature(),
                                "workerPid", process.pid())), events::add);
                events.add(verified);
            } catch (InterruptedException cancelled) {
                events.add(Map.of("type", "cancelled"));
                Thread.currentThread().interrupt();
            } catch (Exception failure) {
                LOG.log(System.Logger.Level.WARNING, "Worker failed for run " + id, failure);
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
}
