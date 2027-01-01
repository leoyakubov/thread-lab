package dev.threadlab.api;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Collections;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class ImageBatchTest {
    static ServletWebServerApplicationContext context;
    static final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll static void start() {
        context = (ServletWebServerApplicationContext) SpringApplication.run(ThreadLabApi.class, "--server.port=0");
    }

    @AfterAll static void stop() {
        context.close();
        client.close();
    }

    private byte[] image(String format) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(48, 48, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }

    private HttpResponse<String> post(int workers, byte[]... files) throws Exception {
        var out = new ByteArrayOutputStream();
        for (var bytes : files) {
            out.write(("--batch\r\nContent-Disposition: form-data; name=\"files\"; filename=\"sample.png\"\r\n"
                    + "Content-Type: image/png\r\n\r\n").getBytes());
            out.write(bytes);
            out.write("\r\n".getBytes());
        }
        out.write("--batch--\r\n".getBytes());
        var url = "http://127.0.0.1:" + context.getWebServer().getPort()
                + "/api/runs/images?workers=" + workers + "&waitMs=10";
        return client.send(HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "multipart/form-data; boundary=batch")
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test void comparesOriginalBytesInSubmissionOrder() throws Exception {
        var jpg = image("jpeg");
        var png = image("png");
        var response = post(2, jpg, png);
        assertEquals(200, response.statusCode());
        var verified = response.body().lines().filter(l -> l.contains("verified")).findFirst().orElseThrow();
        var sha = MessageDigest.getInstance("SHA-256");
        assertTrue(verified.contains("[\"" + HexFormat.of().formatHex(sha.digest(jpg))
                + "\",\"" + HexFormat.of().formatHex(sha.digest(png)) + "\"]"));
        assertEquals(4, response.body().lines().filter(l -> l.contains("\"type\":\"task\"")).count());
    }

    @Test void rejectsInvalidBatchesBeforeStreaming() throws Exception {
        assertEquals(400, post(1, image("png"), new byte[30]).statusCode());
        assertEquals(400, post(1, new byte[0]).statusCode());
        assertEquals(400, post(0, image("jpeg")).statusCode());
        assertEquals(400, post(1, Collections.nCopies(9, image("png")).toArray(byte[][]::new)).statusCode());
        assertEquals(413, post(1, new byte[1024 * 1024 + 1]).statusCode());
        assertEquals(413, post(1, Collections.nCopies(5, new byte[900000]).toArray(byte[][]::new)).statusCode());
    }
}
