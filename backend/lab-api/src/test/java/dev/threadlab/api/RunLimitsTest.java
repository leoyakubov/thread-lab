package dev.threadlab.api;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.concurrent.TimeUnit;

class RunLimitsTest {
    @Test void limitsStartsWithinARollingMinute() {
        var limits = new RunLimits();
        for (int i = 0; i < 30; i++) assertTrue(limits.admit(i));
        assertFalse(limits.admit(TimeUnit.SECONDS.toNanos(59)));
        assertTrue(limits.admit(TimeUnit.MINUTES.toNanos(1)));
    }
}
