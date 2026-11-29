package com.otoviser.backend.tag.web;

import com.otoviser.backend.tag.TagProperties;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.web.ErrorResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed one-minute window per client IP for the messages and call requests that QR scanners send.
 * In-memory, so each backend instance counts on its own.
 */
@Component
@RequiredArgsConstructor
public class PublicRateLimitFilter extends OncePerRequestFilter {

    private static final String PUBLIC_API_PREFIX = "/api/v1/public/";

    private final TagProperties properties;
    private final ErrorResponseWriter errorResponseWriter;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !request.getRequestURI().startsWith(PUBLIC_API_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long minute = currentMinute();
        Window window = windows.compute(request.getRemoteAddr(),
                (ip, existing) -> existing == null || existing.minute() != minute ? new Window(minute) : existing);

        if (window.requests().incrementAndGet() > properties.rateLimit().publicRequestsPerMinute()) {
            long secondsLeft = 60 - Instant.now().getEpochSecond() % 60;
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(secondsLeft));
            errorResponseWriter.write(request, response, ErrorCode.RATE_LIMITED);
            return;
        }
        chain.doFilter(request, response);
    }

    @Scheduled(fixedRate = 5, timeUnit = TimeUnit.MINUTES)
    void evictExpiredWindows() {
        long minute = currentMinute();
        windows.values().removeIf(window -> window.minute() < minute);
    }

    private static long currentMinute() {
        return Instant.now().getEpochSecond() / 60;
    }

    private record Window(long minute, AtomicInteger requests) {

        Window(long minute) {
            this(minute, new AtomicInteger());
        }
    }
}
