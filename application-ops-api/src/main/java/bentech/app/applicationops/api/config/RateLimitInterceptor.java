// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.config;

import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Bucket4j-based rate limiting interceptor.
 * Token buckets are stored in-memory per endpoint key.
 * Rejects requests with HTTP 429 + Retry-After header when limit exceeded.
 *
 * <p>Configured via {@link RateLimit} annotation on controller methods.
 *
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

  private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);
  private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
      Object handler) {
    if (!(handler instanceof HandlerMethod method)) {
      return true;
    }

    RateLimit limit = method.getMethodAnnotation(RateLimit.class);
    if (limit == null) {
      return true; // no rate limit on this endpoint
    }

    String key = buildKey(limit, method);
    Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(limit));

    if (bucket.tryConsume(1)) {
      response.addHeader("X-RateLimit-Remaining", String.valueOf(bucket.getAvailableTokens()));
      return true;
    }

    log.warn("Rate limit exceeded: key={}, method={}", key, request.getRequestURI());
    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setHeader("Retry-After", "60");
    response.setHeader("X-RateLimit-RetryAfter-Seconds", "60");
    response.setContentType("application/json");
    try {
      response.getWriter().write(
          "{\"type\":\"https://api.application-ops.io/errors/rate-limited\","
          + "\"title\":\"Rate Limited\",\"status\":429,"
          + "\"detail\":\"Too many requests. Retry after 60 seconds.\"}");
    } catch (Exception ignored) {
      // response already committed
    }
    return false;
  }

  private String buildKey(RateLimit limit, HandlerMethod method) {
    if (!limit.key().isBlank()) return limit.key();
    return method.getBeanType().getSimpleName() + "#" + method.getMethod().getName();
  }

  private Bucket createBucket(RateLimit limit) {
    var refill = io.github.bucket4j.Refill.greedy(
        limit.refillPerMinute(), Duration.ofMinutes(1));
    var config = io.github.bucket4j.Bandwidth.classic(limit.capacity(), refill);
    return Bucket.builder().addLimit(config).build();
  }
}
