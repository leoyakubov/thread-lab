package dev.threadlab.runner;

import dev.threadlab.core.Execution;
import dev.threadlab.workloads.Workloads;
import dev.threadlab.workloads.Workloads.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkloadEngineTest {
    @Test void profilesPreserveOriginalHashAndVerifyExtraWork() throws Exception {
        var io = new Plan(Profile.IO, 10, 0);
        var cpu = new Plan(Profile.CPU, 0, 2);
        var mixed = new Plan(Profile.MIXED, 11, 2);
        assertEquals(5, mixed.readMs());
        assertEquals(6, mixed.writeMs());
        assertEquals(0, cpu.readMs() + cpu.writeMs());
        var ref = Workloads.generated(1, 8, 42, io).getFirst().call().result();
        var a = Workloads.generated(1, 8, 42, cpu).getFirst().call().result();
        assertEquals(ref.digest(), a.digest());
        assertNotEquals(ref.workDigest(), a.workDigest());
        assertNotEquals(a.workDigest(), Workloads.generated(1, 8, 42, new Plan(Profile.CPU, 0, 3))
                .getFirst().call().result().workDigest());
        assertEquals(a, Workloads.generated(1, 8, 42, mixed).getFirst().call().result());
        for (var plan : List.of(io, cpu, mixed)) {
            var tasks = Workloads.generated(5, 8, 42, plan);
            assertEquals(Execution.sequential(tasks).stream().map(Sample::result).toList(),
                    Execution.fixedPool(tasks, 3).stream().map(Sample::result).toList());
        }
    }

    @Test void preventsUnboundedOrAmbiguousSettings() {
        assertThrows(IllegalArgumentException.class, () -> new Plan(Profile.CPU, 10, 2));
        assertThrows(IllegalArgumentException.class, () -> new Plan(Profile.IO, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> new Plan(Profile.MIXED, 10, 11));
        assertThrows(IllegalArgumentException.class, () -> new Plan(Profile.MIXED, 301, 1).validateWeb(1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Plan(Profile.IO, 10, 0).validateWeb(1, 1, 129));
    }
}
