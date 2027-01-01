package dev.threadlab.api;

import java.net.URI;
import java.net.http.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class RunControllerTest {
    static ServletWebServerApplicationContext context;
    static URI runs;
    static final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll static void setup() {
        context = (ServletWebServerApplicationContext) SpringApplication.run(ThreadLabApi.class, "--server.port=0");
        runs = URI.create("http://127.0.0.1:" + context.getWebServer().getPort() + "/api/runs");
    }

    @AfterAll static void close() {
        if (context != null) context.close();
        client.close();
    }

    static HttpRequest request(int tasks, int workers, int wait) {
        String json = """
                {"tasks":%d,"workers":%d,"waitMs":%d}
                """.formatted(tasks, workers, wait);
        return HttpRequest.newBuilder(runs).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
    }

    private static void assertWorker(String start) {
        long pid = JsonMapper.builder().build().readTree(start.substring(5)).required("workerPid").asLong();
        assertTrue(pid > 0);
        assertNotEquals(ProcessHandle.current().pid(), pid);
    }

    @Test void streamsBothStrategiesAndVerifiesDigests() throws Exception {
        var response = client.send(request(4, 2, 20), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("text/event-stream"));
        String data = response.body();
        assertWorker(data.lines().findFirst().orElseThrow());
        assertEquals(8, data.lines().filter(line -> line.contains("\"type\":\"task\"")).count());
        assertEquals(2, data.lines().filter(line -> line.contains("\"type\":\"timing\"")).count());
        assertTrue(data.contains("\"verified\""));
        assertTrue(data.contains("pool-"));
    }

    @Test void streamsLessonObservations() throws Exception {
        var request = HttpRequest.newBuilder(runs.resolve("experiments/run-vs-start"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        var lines = response.body().lines().filter(line -> line.startsWith("data:")).toList();
        assertEquals(7, lines.size());
        assertTrue(lines.getFirst().contains("\"start\""));
        assertWorker(lines.getFirst());
        assertTrue(lines.get(2).contains("\"thread\":\"main\""));
        assertTrue(lines.get(3).contains("NEW"));
        assertTrue(lines.get(4).contains("worker-1"));
        assertTrue(lines.get(5).contains("TERMINATED"));
        assertTrue(lines.getLast().contains("verified"));
    }

    @Test void streamsAllStatesOfOneThread() throws Exception {
        var request = HttpRequest.newBuilder(runs.resolve("experiments/thread-lifecycle"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("text/event-stream"));
        var lines = response.body().lines().filter(line -> line.startsWith("data:")).toList();
        assertEquals(8, lines.size());
        assertTrue(lines.getFirst().contains("\"start\""));
        var states = java.util.List.of("NEW", "RUNNABLE", "BLOCKED", "WAITING", "TIMED_WAITING", "TERMINATED");
        var mapper = JsonMapper.builder().build();
        long workerId = -1;
        for (int i = 0; i < states.size(); i++) {
            var event = mapper.readTree(lines.get(i + 1).substring("data:".length()));
            assertEquals("observation", event.required("type").asString());
            var point = event.required("point");
            assertEquals(states.get(i), point.required("workerState").asString());
            long id = point.required("threadId").asLong();
            if (i == 0) workerId = id;
            assertTrue(id > 0);
            assertEquals(workerId, id, "Worker changed at " + states.get(i));
        }
        assertTrue(lines.getLast().contains("\"verified\""));
    }

    @Test void streamsBothJoinStrategies() throws Exception {
        var request = HttpRequest.newBuilder(runs.resolve("experiments/sleep-and-join"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("text/event-stream"));
        var mapper = JsonMapper.builder().build();
        var events = response.body().lines().filter(line -> line.startsWith("data:"))
                .map(line -> mapper.readTree(line.substring(5))).toList();
        assertEquals(8, events.size());
        assertEquals("start", events.getFirst().required("type").asString());
        for (int i = 0; i < 6; i++) {
            var event = events.get(i + 1);
            assertEquals("observation", event.required("type").asString());
            var point = event.required("point");
            assertEquals(i < 3 ? "immediate" : "batch", point.required("phase").asString());
            assertEquals("worker-" + (i % 3 + 1), point.required("worker").asString());
            assertTrue(point.required("joinEndMs").asDouble() >= point.required("sleepEndMs").asDouble());
        }
        assertEquals("verified", events.getLast().required("type").asString());
    }

    @Test @Timeout(40) void classicLessonsUseBoundedStreams() throws Exception {
        var mapper = JsonMapper.builder().build();
        for (String slug : dev.threadlab.experiments.ClassicLabs.LESSONS.keySet()) {
            var request = HttpRequest.newBuilder(runs.resolve("experiments/" + slug))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), slug);
            var events = response.body().lines().filter(line -> line.startsWith("data:"))
                    .map(line -> mapper.readTree(line.substring(5))).toList();
            assertEquals("start", events.getFirst().required("type").asString());
            assertEquals("verified", events.getLast().required("type").asString(), slug);
            assertTrue(events.size() >= 3 && events.size() <= 54);
            for (var event : events.subList(1, events.size() - 1)) {
                assertEquals("observation", event.required("type").asString());
                assertTrue(event.required("point").has("actor"));
            }
        }
        var unknown = HttpRequest.newBuilder(runs.resolve("experiments/unknown"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        assertEquals(404, client.send(unknown, HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    @Test void enforcesLimits() throws Exception {
        for (var bad : java.util.List.of(request(25, 1, 100), request(1, 0, 100), request(1, 2, 501))) {
            assertEquals(400, client.send(bad, HttpResponse.BodyHandlers.discarding()).statusCode());
        }
    }

    @Test void cancelsDuringExecution() throws Exception {
        var response = client.send(request(24, 1, 500), HttpResponse.BodyHandlers.ofLines());
        try (var lines = response.body()) {
            var events = lines.iterator();
            var id = Pattern.compile("\"id\":\"([a-f0-9-]+)\"").matcher(events.next());
            assertTrue(id.find());
            var cancel = HttpRequest.newBuilder(URI.create(runs + "/" + id.group(1))).DELETE().build();
            assertEquals(204, client.send(cancel, HttpResponse.BodyHandlers.discarding()).statusCode());
            while (events.hasNext()) if (events.next().contains("cancelled")) return;
            fail("Expected cancellation event");
        }
    }
}
