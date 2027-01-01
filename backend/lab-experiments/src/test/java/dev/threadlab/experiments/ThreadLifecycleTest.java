package dev.threadlab.experiments;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static java.lang.Thread.State.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class ThreadLifecycleTest {
    @Test void capturesAllSixStatesOnOneWorker() throws Exception {
        for (int i = 0; i < 30; i++) {
            var log = new ArrayList<ThreadLifecycle.Snapshot>();
            ThreadLifecycle.observe(log::add);
            assertEquals(List.of(NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING, TERMINATED),
                    log.stream().map(ThreadLifecycle.Snapshot::workerState).toList());
            assertEquals(1, log.stream().map(ThreadLifecycle.Snapshot::threadId).distinct().count());
            assertNotEquals(Thread.currentThread().threadId(), log.getFirst().threadId());
        }
    }

    @Test void cancelledObserverReleasesWorker() {
        var worker = new AtomicReference<Thread>();
        assertThrows(InterruptedException.class, () -> ThreadLifecycle.observe(point -> {
            if (point.workerState() == WAITING) {
                worker.set(Thread.getAllStackTraces().keySet().stream()
                        .filter(t -> t.threadId() == point.threadId()).findFirst().orElseThrow());
                Thread.currentThread().interrupt();
            }
        }));
        assertFalse(worker.get().isAlive());
    }
}
