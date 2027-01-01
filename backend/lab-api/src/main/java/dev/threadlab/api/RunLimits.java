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
            if (size < 0 || size > 1024) {
                response.setStatus(size < 0 ? 411 : 413);
                return;
            }
            if (!admit(System.nanoTime())) {
                response.setHeader("Retry-After", "60");
                response.setStatus(429);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
