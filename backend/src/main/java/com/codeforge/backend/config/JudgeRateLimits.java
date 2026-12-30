package com.codeforge.backend.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class JudgeRateLimits implements WebMvcConfigurer {
    private final int submitSeconds;
    private final int runSeconds;

    JudgeRateLimits(@Value("${app.judge.submit-cooldown-seconds:5}") int submitSeconds,
                    @Value("${app.judge.run-cooldown-seconds:2}") int runSeconds) {
        this.submitSeconds = submitSeconds;
        this.runSeconds = runSeconds;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new Cooldown(submitSeconds))
                .addPathPatterns("/api/submissions", "/api/assignments/*/problems/*/submissions",
                        "/api/contests/*/problems/*/submissions");
        registry.addInterceptor(new Cooldown(runSeconds))
                .addPathPatterns("/api/problems/*/run", "/api/assignments/*/problems/*/run");
    }

    static final class Cooldown implements HandlerInterceptor {
        private final Map<String, Long> deadlines = new HashMap<>();
        private final long interval;
        private long nextCleanup = System.nanoTime();

        Cooldown(int seconds) {
            if (seconds < 0) throw new IllegalArgumentException("Negative judge cooldown");
            interval = seconds * 1_000_000_000L;
        }

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            if (interval == 0 || !"POST".equals(request.getMethod())) return true;
            var principal = request.getUserPrincipal();
            String key = principal == null ? "ip:" + request.getRemoteAddr() : "user:" + principal.getName();
            long wait = acquire(key);
            if (wait > 0) {
                response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(wait));
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "CODE_JUDGE_COOLDOWN");
            }
            return true;
        }

        private synchronized long acquire(String key) {
            long now = System.nanoTime();
            if (now - nextCleanup >= 0) {
                deadlines.values().removeIf(deadline -> deadline - now <= 0);
                nextCleanup = now + 60_000_000_000L;
            }
            long remaining = deadlines.getOrDefault(key, now) - now;
            if (remaining > 0) return 1 + (remaining - 1) / 1_000_000_000L;
            deadlines.put(key, now + interval);
            return 0;
        }
    }
}
