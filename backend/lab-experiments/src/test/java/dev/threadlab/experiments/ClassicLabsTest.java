package dev.threadlab.experiments;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static dev.threadlab.experiments.ClassicLabs.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class ClassicLabsTest {
    List<Step> run(String slug) throws Exception {
        var steps = new CopyOnWriteArrayList<Step>();
        LESSONS.get(slug).run(steps::add);
        return List.copyOf(steps);
    }

    @Test void interruptionClearsAndRestoresStatus() throws Exception {
        assertEquals(List.of("false", "request", "false", "true", "true", "false", "TERMINATED"),
                run("interruption").stream().map(Step::value).toList());
    }

    @Test void shutdownInTwoChildren() throws Exception {
        var steps = run("daemon-threads");
        assertEquals("finished", steps.get(2).value());
        assertEquals("Daemon", steps.getLast().actor());
        assertTrue(List.of("finished", "unfinished").contains(steps.getLast().value()));
    }

    @Test void prioritiesAllowAnyArrivalOrder() throws Exception {
        var steps = run("thread-priorities");
        assertEquals(9, steps.size());
        for (int i = 0; i < 9; i += 3) {
            assertEquals(List.of("P1", "P10", "P5"),
                    steps.subList(i, i + 3).stream().map(Step::value).sorted().toList());
        }
    }

    @Test void oneThreadPerInputMatchesSerialDigests() throws Exception {
        var steps = run("thread-per-task");
        var tasks = dev.threadlab.workloads.Workloads.simulatedIo(4, 0, 42);
        assertEquals(4, steps.subList(4, 8).stream().map(Step::detail).map(s -> s.split(" ")[1]).distinct().count());
        for (int i = 0; i < 4; i++) {
            assertTrue(steps.get(i).amount() >= 0);
            assertEquals(tasks.get(i).call().digest().substring(0, 10), steps.get(i + 4).value());
        }
    }

    @Test void lostUpdateAndRepair() throws Exception {
        for (int trial = 0; trial < 12; trial++) {
            assertEquals(List.of("0", "0", "1", "1", "1"),
                    run("race-conditions").stream().map(Step::value).toList());
            var safe = run("synchronized");
            assertEquals(List.of("0", "1", "1", "2", "2"), safe.stream().map(Step::value).toList());
            assertEquals(safe.get(0).actor(), safe.get(1).actor());
            assertNotEquals(safe.get(1).actor(), safe.get(2).actor());
        }
    }

    @Test void bothLockScopesPreserveUpdates() throws Exception {
        var steps = run("lock-contention");
        assertEquals(8, steps.size());
        assertTrue(steps.get(3).detail().startsWith("3 updates"));
        assertTrue(steps.get(7).detail().startsWith("3 updates"));
        assertTrue(steps.stream().allMatch(s -> s.amount() >= 0 && Double.isFinite(s.amount())));
    }

    @Test void deadlockIsIsolatedAndFixed() throws Exception {
        var steps = run("deadlocks");
        assertEquals("2 blocked", steps.get(2).value());
        assertEquals("2 finished", steps.getLast().value());
        assertNull(java.lang.management.ManagementFactory.getThreadMXBean().findMonitorDeadlockedThreads(),
                "The parent JVM must be free of deadlocked monitors");
    }

    @Test void queueWaitsAtBothBoundariesAndDrainsInOrder() throws Exception {
        for (int i = 0; i < 20; i++) {
            var steps = run("producer-consumer");
            assertTrue(steps.stream().anyMatch(s -> s.action().contains("full") && s.amount() == 2));
            assertTrue(steps.stream().anyMatch(s -> s.action().contains("empty") && s.amount() == 0));
            assertTrue(steps.stream().allMatch(s -> s.amount() >= 0 && s.amount() <= 2));
            assertEquals(List.of("Take 1", "Take 2", "Take 3", "Take 4"),
                    steps.stream().map(Step::action).filter(a -> a.startsWith("Take")).toList());
            assertEquals("[]", steps.getLast().value());
        }
    }
}
