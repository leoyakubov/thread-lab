package dev.threadlab.experiments;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Copy one self-contained class from the executable Spring jar. No client-supplied commands. */
final class ChildJvm {
    private static final Semaphore SLOT = new Semaphore(1);

    static List<String> run(Class<?> probe, boolean mode) throws Exception {
        if (probe != LockProbe.class && probe != ShutdownProbe.class) throw new IllegalArgumentException();
        if (!SLOT.tryAcquire(2, TimeUnit.SECONDS)) throw new TimeoutException("Child JVM is busy");
        try {
            Path root = Files.createTempDirectory("threadlab-");
            try {
                String resource = probe.getName().replace('.', '/') + ".class";
                Path file = root.resolve(resource);
                Files.createDirectories(file.getParent());
                try (var in = probe.getResourceAsStream("/" + resource)) {
                    Files.copy(in, file);
                }
                String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
                var builder = new ProcessBuilder(java, "-Xms8m", "-Xmx24m", "-XX:+UseSerialGC",
                        "-XX:ActiveProcessorCount=1", "-cp", root.toString(), probe.getName(), String.valueOf(mode));
                builder.environment().clear();
                Process child = builder.start();
                try {
                    if (!child.waitFor(6, TimeUnit.SECONDS)) throw new TimeoutException("Child JVM timeout");
                    if (child.exitValue() != 0) throw new IllegalStateException("Probe failed");
                    try (var output = child.inputReader()) {
                        return output.lines().toList();
                    }
                } finally {
                    if (child.isAlive()) child.destroyForcibly().waitFor();
                }
            } finally {
                try (var files = Files.walk(root)) {
                    for (Path path : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
        } finally {
            SLOT.release();
        }
    }
}
