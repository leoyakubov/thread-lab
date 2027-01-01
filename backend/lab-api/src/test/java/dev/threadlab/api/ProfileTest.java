package dev.threadlab.api;

import java.net.URI;
import java.net.http.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class ProfileTest {
    @Test void apiChecksSettingsAndStreamsOrderedStageTimes() throws Exception {
        try (var context = (ServletWebServerApplicationContext) SpringApplication.run(ThreadLabApi.class, "--server.port=0");
             var client = HttpClient.newHttpClient()) {
            var uri = URI.create("http://127.0.0.1:" + context.getWebServer().getPort() + "/api/runs");
            var mapper = JsonMapper.builder().build();
            for (String mode : List.of("CPU", "MIXED", "IO", "UNKNOWN", "INVALID")) {
                String body = """
                        {"profile":"%s","tasks":3,"workers":2,"waitMs":%d,"intensity":%d,"sizeKiB":128}
                        """.formatted(mode.equals("INVALID") ? "CPU" : mode, mode.equals("CPU") ? 0 : 10,
                                mode.equals("IO") ? 0 : 2);
                var req = HttpRequest.newBuilder(uri).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                var response = client.send(req, HttpResponse.BodyHandlers.ofString());
                if (mode.equals("UNKNOWN") || mode.equals("INVALID")) {
                    assertEquals(400, response.statusCode());
                    continue;
                }
                assertEquals(200, response.statusCode());
                var events = response.body().lines().filter(l -> l.startsWith("data:"))
                        .map(l -> mapper.readTree(l.substring(5))).toList();
                assertEquals("verified", events.getLast().required("type").asString());
                var tasks = events.stream().filter(e -> e.required("type").asString().equals("task")).toList();
                assertEquals(6, tasks.size());
                for (var t : tasks) {
                    double start = t.required("computeStartMs").asDouble();
                    double end = t.required("computeEndMs").asDouble();
                    assertTrue(t.required("startMs").asDouble() <= start && start <= end
                            && end <= t.required("endMs").asDouble());
                }
            }
        }
    }
}
