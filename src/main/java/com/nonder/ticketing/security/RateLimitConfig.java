package com.nonder.ticketing.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Limits login and register requests per IP address, to slow down password guessing. */
@Configuration
class RateLimitConfig implements WebMvcConfigurer, HandlerInterceptor {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final int requestsPerMinute;
    private final Map<String, Integer> requestsByIp = new HashMap<>();
    private Instant windowEnd = Instant.MIN;

    RateLimitConfig(@Value("${app.rate-limit.requests-per-minute}") int requestsPerMinute) {
        this.requestsPerMinute = requestsPerMinute;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/auth/login", "/api/auth/register");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!isAllowed(request.getRemoteAddr(), Instant.now())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again later");
        }
        return true;
    }

    synchronized boolean isAllowed(String ip, Instant now) {
        if (!now.isBefore(windowEnd)) {
            requestsByIp.clear();
            windowEnd = now.plus(WINDOW);
        }
        return requestsByIp.merge(ip, 1, Integer::sum) <= requestsPerMinute;
    }
}