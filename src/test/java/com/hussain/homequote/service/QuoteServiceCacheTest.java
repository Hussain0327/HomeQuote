package com.hussain.homequote.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.domain.QuoteStatus;
import com.hussain.homequote.exception.QuoteNotFoundException;
import com.hussain.homequote.repository.QuoteRepository;
import com.hussain.homequote.testsupport.MutableClock;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class QuoteServiceCacheTest {

  @TestConfiguration
  static class TestClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock(Instant.now());
    }
  }

  @Autowired private QuoteService service;
  @Autowired private QuoteRepository repository;
  @Autowired private MutableClock clock;
  @Autowired private JdbcTemplate jdbc;

  private UUID id;

  @BeforeEach
  void cacheOneQuote() {
    jdbc.update("DELETE FROM quotes");
    clock.set(Instant.now());
    Property property =
        new Property(
            new BigDecimal("400000"),
            Year.now().getValue() - 20,
            2000,
            "07069",
            ConstructionType.BRICK,
            10,
            0);
    Coverage coverage = new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));
    id = service.createQuote(property, coverage).getId();
    service.getQuote(id);
  }

  @Test
  void repeatedReadsSkipTheDatabase() {
    jdbc.update("DELETE FROM quotes");

    assertThat(service.getQuote(id).getId()).isEqualTo(id);
  }

  @Test
  void acceptEvictsTheCachedQuote() {
    service.acceptQuote(id);

    assertThat(service.getQuote(id).getStatus()).isEqualTo(QuoteStatus.ACCEPTED);
  }

  @Test
  void rejectEvictsTheCachedQuote() {
    service.rejectQuote(id);

    assertThat(service.getQuote(id).getStatus()).isEqualTo(QuoteStatus.REJECTED);
  }

  @Test
  void deleteEvictsTheCachedQuote() {
    service.deleteQuote(id);

    assertThatThrownBy(() -> service.getQuote(id)).isInstanceOf(QuoteNotFoundException.class);
  }

  @Test
  void acceptIgnoresTheCacheAndReadsCurrentState() {
    Quote current = repository.findById(id).orElseThrow();
    current.reject();
    repository.save(current);

    assertThatThrownBy(() -> service.acceptQuote(id)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void cachedQuoteStillExpires() {
    clock.advance(Duration.ofDays(30));

    assertThat(service.getQuote(id).getStatus()).isEqualTo(QuoteStatus.EXPIRED);
  }
}
