package com.platform.expense_service.idempotency;


import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String REDIS_KEY_PREFIX = "idempotency:";
    private static final Duration LOCK_TTL = Duration.ofMinutes(2);
    private static final Duration CACHE_TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public IdempotencyFilter(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod())
                || request.getHeader(IDEMPOTENCY_HEADER) == null;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String idempotencyKey = request.getHeader(IDEMPOTENCY_HEADER).trim();
        if (idempotencyKey.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        String redisKey = REDIS_KEY_PREFIX + request.getRequestURI() + ":" + idempotencyKey;

        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(redisKey, IdempotentResponse.IN_PROGRESS_MARKER, LOCK_TTL);

        if (Boolean.FALSE.equals(acquired)) {
            handleExistingKey(redisKey, response);
            return;
        }

        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);

        try {
            filterChain.doFilter(request, responseWrapper);

            int status = responseWrapper.getStatus();
            if (status >= 200 && status < 500) {
                String responseBody = new String(responseWrapper.getContentAsByteArray(), StandardCharsets.UTF_8);
                IdempotentResponse cached = new IdempotentResponse(
                        status,
                        responseWrapper.getContentType(),
                        responseBody
                );
                redisTemplate.opsForValue().set(redisKey, objectMapper.writeValueAsString(cached), CACHE_TTL);
            } else {
                redisTemplate.delete(redisKey);
            }

            responseWrapper.copyBodyToResponse();

        } catch (Exception ex) {
            redisTemplate.delete(redisKey);
            throw ex;
        }
    }

    private void handleExistingKey(String redisKey, HttpServletResponse response) throws IOException {
        String existingValue = redisTemplate.opsForValue().get(redisKey);

        if (existingValue == null || IdempotentResponse.IN_PROGRESS_MARKER.equals(existingValue)) {
            response.setStatus(HttpStatus.CONFLICT.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("""
                    {
                      "title": "Concurrent Duplicate Request",
                      "status": 409,
                      "detail": "A request with this Idempotency-Key is currently being processed."
                    }
                    """);
            return;
        }

        IdempotentResponse cached = objectMapper.readValue(existingValue, IdempotentResponse.class);
        response.setStatus(cached.status());
        if (cached.contentType() != null) {
            response.setContentType(cached.contentType());
        }
        response.setHeader("X-Idempotent-Replay", "true");
        response.getWriter().write(cached.body());
    }
}