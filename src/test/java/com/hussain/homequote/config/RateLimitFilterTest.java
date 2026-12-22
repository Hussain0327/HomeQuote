package com.hussain.homequote.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.hussain.homequote.testsupport.MutableClock;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

  private static final String CLIENT = "10.0.0.1";
  private static final String API_PATH = "/api/quotes";

  private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
  // Two requests at once, then one more every two seconds.
  private final RateLimitFilter filter = new RateLimitFilter(2, 0.5, clock);

  private MockHttpServletResponse send(String ip, String path)
      throws ServletException, IOException {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
    request.setServletPath(path);
    request.setRemoteAddr(ip);
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    boolean reachedApplication = chain.getRequest() != null;
    assertThat(reachedApplication).isEqualTo(response.getStatus() == 200);
    return response;
  }

  private void exhaust(String ip) throws ServletException, IOException {
    assertThat(send(ip, API_PATH).getStatus()).isEqualTo(200);
    assertThat(send(ip, API_PATH).getStatus()).isEqualTo(200);
  }

  @Test
  void rejectsRequestsOverCapacity() throws ServletException, IOException {
    exhaust(CLIENT);

    MockHttpServletResponse rejected = send(CLIENT, API_PATH);

    assertThat(rejected.getStatus()).isEqualTo(429);
    assertThat(rejected.getHeader("Retry-After")).isEqualTo("2");
    assertThat(rejected.getContentType()).startsWith("application/problem+json");
    assertThat(rejected.getContentAsString()).contains("\"status\":429");
  }

  @Test
  void refillsOverTime() throws ServletException, IOException {
    exhaust(CLIENT);

    clock.advance(Duration.ofSeconds(1));
    assertThat(send(CLIENT, API_PATH).getStatus()).isEqualTo(429);

    clock.advance(Duration.ofSeconds(1));
    assertThat(send(CLIENT, API_PATH).getStatus()).isEqualTo(200);
    assertThat(send(CLIENT, API_PATH).getStatus()).isEqualTo(429);
  }

  @Test
  void refillNeverExceedsCapacity() throws ServletException, IOException {
    exhaust(CLIENT);
    clock.advance(Duration.ofHours(1));

    exhaust(CLIENT);

    assertThat(send(CLIENT, API_PATH).getStatus()).isEqualTo(429);
  }

  @Test
  void limitsEachClientSeparately() throws ServletException, IOException {
    exhaust(CLIENT);
    assertThat(send(CLIENT, API_PATH).getStatus()).isEqualTo(429);

    assertThat(send("10.0.0.2", API_PATH).getStatus()).isEqualTo(200);
  }

  @Test
  void ignoresPathsOutsideTheApi() throws ServletException, IOException {
    exhaust(CLIENT);
    assertThat(send(CLIENT, API_PATH).getStatus()).isEqualTo(429);

    assertThat(send(CLIENT, "/index.html").getStatus()).isEqualTo(200);
  }
}
