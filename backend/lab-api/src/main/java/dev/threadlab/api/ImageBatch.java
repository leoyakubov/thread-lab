package dev.threadlab.api;

import dev.threadlab.workloads.Workloads;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

final class ImageBatch {
    private static final int MIB = 1024 * 1024;

    static List<Callable<Workloads.Result>> tasks(List<MultipartFile> files, int waitMs) {
        if (files.isEmpty() || files.size() > 8) throw invalid();
        var tasks = new ArrayList<Callable<Workloads.Result>>();
        long total = 0;
        for (var file : files) {
            total += file.getSize();
            if (file.getSize() > MIB || total > 4 * MIB) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
            }
            try {
                byte[] input = file.getBytes();
                checkHeader(input);
                // Own the bytes before starting the stream. Never use client names as paths.
                tasks.add(Workloads.digestTask(tasks.size(), input, waitMs));
            } catch (IOException | IllegalArgumentException malformed) {
                throw invalid();
            }
        }
        return List.copyOf(tasks);
    }

    // Inspect the container without allocating a raster or trusting the client MIME type.
    private static void checkHeader(byte[] bytes) throws IOException {
        int n = bytes.length;
        if (n < 24) throw invalid();
        boolean jpeg = bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8
                && bytes[n - 2] == (byte) 0xff && bytes[n - 1] == (byte) 0xd9;
        boolean png = bytes[0] == (byte) 0x89 && bytes[1] == 'P'
                && bytes[n - 8] == 'I' && bytes[n - 7] == 'E' && bytes[n - 6] == 'N' && bytes[n - 5] == 'D';
        if (!jpeg && !png) throw invalid();
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var reader = ImageIO.getImageReadersByFormatName(jpeg ? "JPEG" : "PNG").next();
            try {
                reader.setInput(stream, true, true);
                if (reader.getWidth(0) <= 0 || reader.getHeight(0) <= 0) throw invalid();
            } finally {
                reader.dispose();
            }
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected 1–8 JPEG or PNG images");
    }
}
