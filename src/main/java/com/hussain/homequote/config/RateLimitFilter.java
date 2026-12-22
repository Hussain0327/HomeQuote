package com.hussain.homequote.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits API requests per client IP with a token bucket.
 *
 * <p>Each client may burst up to {@code capacity} requests and regains {@code refillPerSecond}
 * requests every second. Requests over the limit get a 429 response with a {@code Retry-After}
 * header and never reach the controllers.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

  private static final int MAX_TRACKED_CLIENTS = 10_000;

  private final int capacity;
  private final double refillPerSecond;
  private final Clock clock;
  // shortcut: limits are per instance, move the buckets to Redis when running more than one.
  private final Cache<String, Bucket> buckets;

  public RateLimitFilter(
      @Value("${homequote.rate-limit.capacity}") int capacity,
      @Value("${homequote.rate-limit.refill-per-second}") double refillPerSecond,
      Clock clock) {
    if (capacity < 1 || !(refillPerSecond > 0)) {
      throw new IllegalArgumentException("Rate limit capacity and refill rate must be positive");
    }

    this.capacity = capacity;
    this.refillPerSecond = refillPerSecond;
    this.clock = clock;
    // An idle bucket is full again after this long, so dropping it loses nothing.
    Duration timeToFull = Duration.ofSeconds((long) Math.ceil(capacity / refillPerSecond));
    this.buckets =
        Caffeine.newBuilder()
            .maximumSize(MAX_TRACKED_CLIENTS)
            .expireAfterAccess(timeToFull)
            .build();
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    // The servlet path is decoded, so encoded variants such as /%61pi cannot bypass the limit.
    return !request.getServletPath().startsWith("/api/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    long retryAfterSeconds =
        buckets.get(request.getRemoteAddr(), ip -> new Bucket()).secondsUntilAllowed();

    if (retryAfterSeconds == 0) {
      chain.doFilter(request, response);
      return;
    }

    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response
        .getWriter()
        .write(
            """
            {"title":"Too Many Requests","status":429,\
            "detail":"Rate limit exceeded. Try again later."}""");
  }

  private final class Bucket {
    private double tokens = capacity;
    private Instant lastRefill = clock.instant();

    /** Takes a token and returns 0, or returns the seconds to wait if none is available. */
    synchronized long secondsUntilAllowed() {
      Instant now = clock.instant();
      // The wall clock can be set back; never let that remove tokens.
      double elapsedSeconds = Math.max(0, Duration.between(lastRefill, now).toNanos() / 1e9);
      tokens = Math.min(capacity, tokens + elapsedSeconds * refillPerSecond);
      lastRefill = now;

      if (tokens >= 1) {
        tokens--;
        return 0;
      }

      return (long) Math.ceil((1 - tokens) / refillPerSecond);
    }
  }
}
