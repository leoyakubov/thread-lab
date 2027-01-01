package dev.threadlab.experiments;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.RejectedExecutionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static dev.threadlab.experiments.ClassicLabs.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class MemoryLabsTest {
    private List<Step> trace(String slug) throws Exception {
        var steps = new CopyOnWriteArrayList<Step>();
        LESSONS.get(slug).run(steps::add);
        return List.copyOf(steps);
    }

    @Test void boundedPollsAllowEitherSchedule() throws Exception {
        var flags = trace("stop-flag");
        for (int index : List.of(2, 5)) assertTrue(List.of("Seen", "Limit").contains(flags.get(index).value()));
        var delivery = trace("release-acquire");
        assertEquals(delivery.get(2).value().equals("true") ? "42" : "Skipped", delivery.get(3).value());
    }

    @Test void incrementsAndJoin() throws Exception {
        assertEquals(List.of("0","0","1","1","1","2"), trace("volatile-counter").stream().map(Step::value).toList());
        assertEquals("42", trace("happens-before").getLast().value());
    }

    @Test void everyTrialCountedAndVolatileForbidsDoubleZero() throws Exception {
        var steps = trace("store-buffering");
        for (String mode : List.of("Plain", "Volatile")) {
            assertEquals(StoreBuffering.TRIALS, steps.stream().filter(s -> s.actor().equals(mode)).mapToDouble(Step::amount).sum());
        }
        assertEquals("0, 0", steps.get(4).action());
        assertEquals(0, steps.get(4).amount());
    }

    @Test void publicationAndInitialization() throws Exception {
        assertEquals(List.of("[a]", "[a]", "[a, b]", "[a, b]", "[a]", "[a, b]"),
                trace("safe-publication").stream().map(Step::value).toList());
        var steps = trace("double-checked-locking");
        assertEquals("1", steps.getFirst().value());
        assertEquals(List.of("1", "42", "42"), steps.stream().skip(3).map(Step::value).toList());
    }

    @Test void poolDrainsAndRejectsEvenWithFreeSlots() throws Exception {
        var steps = trace("worker-pool");
        assertEquals(2, steps.stream().filter(s -> s.action().equals("Start")).map(Step::actor).distinct().count());
        assertEquals(List.of("Job 3", "Job 4"), steps.stream().filter(s -> s.action().equals("Run")).map(Step::value).sorted().toList());
        assertEquals("Drained", steps.getLast().value());
        try (var pool = new TeachingPool(2, e -> fail(e))) {
            pool.shutdown();
            assertThrows(RejectedExecutionException.class, () -> pool.execute(() -> fail()));
            pool.join();
        }
    }

    @Test void taskFailureInterruptAndDiscard() throws Exception {
        var steps = trace("pool-shutdown");
        assertEquals("Caught", steps.getFirst().action());
        assertTrue(steps.stream().anyMatch(s -> s.action().equals("Interrupted")));
        assertTrue(steps.stream().anyMatch(s -> s.action().equals("Discarded") && s.amount() == 1));
        assertEquals("Stopped", steps.getLast().value());
    }

    @Test void fullAndClosedBuffersReject() throws Exception {
        var queue = new BoundedBuffer<Integer>(1);
        queue.submit(1);
        assertThrows(RejectedExecutionException.class, () -> queue.submit(2));
        queue.close(false);
        assertEquals(1, queue.take());
        assertNull(queue.take());
        assertThrows(RejectedExecutionException.class, () -> queue.put(3));
    }
}
