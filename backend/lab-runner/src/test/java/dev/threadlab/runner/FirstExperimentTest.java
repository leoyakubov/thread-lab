package dev.threadlab.runner;

import dev.threadlab.core.Execution;
import dev.threadlab.workloads.Workloads;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class FirstExperimentTest {
    @Test
    void bothStrategiesReturnEveryIdAndTheSameDigestForTheSameSeed() throws Exception {
        var baseline = Execution.sequential(Workloads.simulatedIo(20, 0, 42));
        assertEquals(20, baseline.size());
        for (int i = 0; i < baseline.size(); i++) {
            assertEquals(i, baseline.get(i).id());
        }
        for (int workers : List.of(1, 4, 8)) {
            assertEquals(baseline, Execution.fixedPool(Workloads.simulatedIo(20, 0, 42), workers));
        }
        assertNotEquals(baseline, Execution.sequential(Workloads.simulatedIo(20, 0, 43)));
    }

    @Test
    void workersOverlapAndResultsFollowSubmissionOrder() throws Exception {
        var secondStarted = new CountDownLatch(1);
        List<Callable<Integer>> tasks = List.of(
                () -> {
                    assertTrue(secondStarted.await(3, TimeUnit.SECONDS));
                    return 1;
                },
                () -> {
                    secondStarted.countDown();
                    return 2;
                });
        assertEquals(List.of(1, 2), Execution.fixedPool(tasks, 2));
    }

    @Test
    void failuresReachTheCaller() {
        var failure = new IllegalStateException("Expected failure");
        List<Callable<Integer>> tasks = List.of(() -> { throw failure; });
        assertSame(failure, assertThrows(IllegalStateException.class, () -> Execution.sequential(tasks)));
        assertSame(failure, assertThrows(ExecutionException.class, () -> Execution.fixedPool(tasks, 1)).getCause());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> Workloads.simulatedIo(0, 0, 42));
        assertThrows(IllegalArgumentException.class, () -> Workloads.simulatedIo(1, -1, 42));
        assertThrows(IllegalArgumentException.class, () -> Execution.fixedPool(List.of(), 0));
    }
}
