package dev.threadlab.experiments;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(8)
class SleepAndJoinTest {
    @Test void comparesIdenticalDelaysAndOrdersLaunchesAroundJoins() throws Exception {
        var log = new ArrayList<SleepAndJoin.Timing>();
        SleepAndJoin.compare(log::add);
        assertEquals(6, log.size());
        for (int i = 0; i < log.size(); i++) {
            var point = log.get(i);
            assertEquals(i < 3 ? "immediate" : "batch", point.phase());
            assertEquals("worker-" + (1 + i % 3), point.worker());
            assertEquals(300 - i % 3 * 100, point.delayMs());
            assertTrue(point.launchMs() <= point.sleepStartMs());
            assertTrue(point.sleepStartMs() < point.sleepEndMs());
            assertTrue(point.sleepEndMs() <= point.joinEndMs());
            assertTrue(point.joinStartMs() <= point.joinEndMs());
            if (i == 1 || i == 2) assertTrue(point.launchMs() >= log.get(i - 1).joinEndMs());
            if (i >= 3) assertTrue(point.launchMs() <= log.get(3).joinStartMs());
        }
    }

    @Test void interruptedCallerCannotPublishAnIncompleteSleep() {
        var log = new ArrayList<SleepAndJoin.Timing>();
        assertThrows(InterruptedException.class, () -> SleepAndJoin.compare(point -> {
            log.add(point);
            Thread.currentThread().interrupt();
        }));
        assertEquals(List.of("worker-1"), log.stream().map(SleepAndJoin.Timing::worker).toList());
    }
}
