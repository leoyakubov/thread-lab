package dev.threadlab.experiments;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

class RunVsStartTest {
    @Test @Timeout(5)
    void sameTaskRunsOnTwoDifferentThreads() throws InterruptedException {
        var log = new ArrayList<RunVsStart.Observation>();
        RunVsStart.compare(log::add);
        assertEquals(List.of("created", "task", "beforeStart", "task", "joined"),
                log.stream().map(RunVsStart.Observation::step).toList());
        long caller = Thread.currentThread().threadId();
        assertEquals(caller, log.get(1).threadId());
        assertEquals(Thread.State.NEW, log.get(0).workerState());
        assertEquals(Thread.State.NEW, log.get(2).workerState());
        assertNotEquals(caller, log.get(3).threadId());
        assertEquals("worker-1", log.get(3).thread());
        assertEquals(caller, log.get(4).threadId());
        assertEquals(Thread.State.TERMINATED, log.get(4).workerState());
    }
}
