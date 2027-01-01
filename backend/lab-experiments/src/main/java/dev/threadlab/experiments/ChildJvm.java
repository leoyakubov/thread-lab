package dev.threadlab.experiments;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Each worker owns at most one shutdown or deadlock probe. */
final class ChildJvm {
    private static final Semaphore SLOT = new Semaphore(1);
    private static Process probeProcess;
    private static boolean stopping;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(ChildJvm::shutdown, "stop-probe"));
    }

    private static synchronized Process launch(ProcessBuilder builder) throws Exception {
        if (stopping) throw new InterruptedException();
        return probeProcess = builder.start();
    }

    private static synchronized void shutdown() {
        stopping = true;
        stopProbe();
    }

    private static synchronized void stopProbe() {
        if (probeProcess != null && probeProcess.isAlive()) {
            probeProcess.destroyForcibly().onExit().join();
        }
        probeProcess = null;
    }

    static List<String> run(Class<?> probe, boolean mode) throws Exception {
        if (probe != LockProbe.class && probe != ShutdownProbe.class) throw new IllegalArgumentException();
        if (!SLOT.tryAcquire(2, TimeUnit.SECONDS)) throw new TimeoutException("Child JVM is busy");
        try {
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classes = Path.of(probe.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
            var builder = new ProcessBuilder(java, "-Xms8m", "-Xmx24m", "-XX:+UseSerialGC",
                    "-XX:ActiveProcessorCount=1", "-cp", classes, probe.getName(), String.valueOf(mode));
            builder.environment().clear();
            Process child = launch(builder);
            if (!child.waitFor(6, TimeUnit.SECONDS)) throw new TimeoutException("Child JVM timeout");
            if (child.exitValue() != 0) throw new IllegalStateException("Probe failed");
            try (var output = child.inputReader()) {
                return output.lines().toList();
            }
        } finally {
            stopProbe();
            SLOT.release();
        }
    }
}
