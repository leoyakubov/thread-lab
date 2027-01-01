package dev.threadlab.api;

import java.time.Duration;
import dev.threadlab.workloads.Workloads.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(12)
class WorkerProcessTest {
    @Test void eachRunUsesAFreshProcessAndReapsItBeforeReturning() throws Exception {
        try (var cp = new WorkerClasspath()) {
            assertFalse(cp.value().contains("spring-boot"));
            var runner = new WorkerProcess(cp, Duration.ofSeconds(5));
            var processes = new ArrayList<Process>();
            var result = runner.run(WorkerProcess.lesson("run-vs-start"), processes::add, event -> {});
            assertEquals("verified", result.get("type"));
            runner.run(WorkerProcess.batch(2, 2, new Plan(Profile.IO, 10, 0), 1, List.of()), processes::add, event -> {});
            assertEquals(2, processes.size());
            assertFalse(processes.stream().anyMatch(Process::isAlive));
            assertNotEquals(processes.getFirst().pid(), processes.getLast().pid());
            assertNotEquals(ProcessHandle.current().pid(), processes.getFirst().pid());
        }
    }

    @Test void deadlineReapsWorkerWhilePipeIsWaiting() throws Exception {
        try (var cp = new WorkerClasspath()) {
            var runner = new WorkerProcess(cp, Duration.ofMillis(150));
            var process = new AtomicReference<Process>();
            assertThrows(TimeoutException.class, () -> runner.run(
                    WorkerProcess.batch(24, 1, new Plan(Profile.IO, 500, 0), 1, List.of()), process::set, event -> {}));
            assertFalse(process.get().isAlive());
        }
    }

    @Test void interruptionReapsWorkerAndAllowsANewRun() throws Exception {
        try (var cp = new WorkerClasspath()) {
            var runner = new WorkerProcess(cp, Duration.ofSeconds(5));
            var process = new AtomicReference<Process>();
            assertThrows(InterruptedException.class, () ->
                    runner.run(WorkerProcess.batch(24, 1, new Plan(Profile.IO, 500, 0), 1, List.of()), child -> {
                        process.set(child);
                        Thread.currentThread().interrupt();
                    }, event -> {}));
            assertFalse(process.get().isAlive());
            assertEquals("verified", runner.run(WorkerProcess.lesson("thread-lifecycle"),
                    process::set, event -> {}).get("type"));
        }
    }

    @Test void workerFailureCannotVerifyTheRun() throws Exception {
        try (var cp = new WorkerClasspath()) {
            var runner = new WorkerProcess(cp, Duration.ofSeconds(5));
            var process = new AtomicReference<Process>();
            assertThrows(ExecutionException.class, () ->
                    runner.run(WorkerProcess.lesson("unknown"), process::set, event -> fail()));
            assertFalse(process.get().isAlive());
        }
    }
}
