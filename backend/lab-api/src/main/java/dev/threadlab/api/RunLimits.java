package dev.threadlab.api;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
final class RunLimits extends OncePerRequestFilter {
    private final java.util.concurrent.Semaphore uploads = new java.util.concurrent.Semaphore(2);
    private final ArrayDeque<Long> recent = new ArrayDeque<>();

    // One shared budget per JVM bounds work without relying on forwarded client IPs.
    synchronized boolean admit(long now) {
        while (!recent.isEmpty() && now - recent.peekFirst() >= TimeUnit.MINUTES.toNanos(1)) {
            recent.removeFirst();
        }
        if (recent.size() >= 30) return false;
        recent.addLast(now);
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws IOException, ServletException {
        if (request.getMethod().equals("POST")) {
            long size = request.getContentLengthLong();
            boolean upload = request.getRequestURI().equals("/api/runs/images");
            if (size < 0 || size > (upload ? 4160 * 1024 : 1024)) {
                response.setStatus(size < 0 ? 411 : 413);
                return;
            }
            if (!admit(System.nanoTime()) || (upload && !uploads.tryAcquire())) {
                response.setHeader("Retry-After", "60");
                response.setStatus(429);
                return;
            }
            if (upload) {
                try {
                    chain.doFilter(request, response);
                } finally {
                    uploads.release();
                }
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
