package dev.threadlab.api;

import dev.threadlab.core.Execution;
import dev.threadlab.experiments.ExperimentWorker;
import dev.threadlab.workloads.Workloads;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import org.springframework.boot.system.ApplicationHome;
import org.springframework.stereotype.Component;

/** Build a Spring-free classpath once for both exploded Maven builds and the executable API jar. */
@Component
final class WorkerClasspath implements AutoCloseable {
    private final List<Path> entries = new ArrayList<>();
    private Path directory;

    WorkerClasspath() throws Exception {
        File source = new ApplicationHome(ThreadLabApi.class).getSource();
        if (source != null && source.isFile()) {
            try (var archive = new ZipFile(source)) {
                directory = Files.createTempDirectory("threadlab-worker-");
                for (String module : List.of("lab-core", "lab-workloads", "lab-experiments")) {
                    var jar = archive.stream()
                            .filter(e -> e.getName().startsWith("BOOT-INF/lib/" + module + "-")
                                    && e.getName().endsWith(".jar"))
                            .findFirst().orElseThrow(() -> new IOException("Missing worker module " + module));
                    Path path = directory.resolve(module + ".jar");
                    entries.add(path);
                    try (var input = archive.getInputStream(jar)) {
                        Files.copy(input, path);
                    }
                }
            } catch (Exception error) {
                close();
                throw error;
            }
        } else {
            for (var type : List.of(Execution.class, Workloads.class, ExperimentWorker.class)) {
                entries.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()));
            }
        }
    }

    String value() {
        return String.join(File.pathSeparator, entries.stream().map(Path::toString).toList());
    }

    @Override public void close() throws IOException {
        if (directory != null) {
            for (Path entry : entries) Files.deleteIfExists(entry);
            Files.deleteIfExists(directory);
        }
    }
}
