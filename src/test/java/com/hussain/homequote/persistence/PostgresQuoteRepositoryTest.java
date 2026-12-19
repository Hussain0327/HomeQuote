package com.hussain.homequote.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.domain.QuoteStatus;
import com.hussain.homequote.testsupport.MutableClock;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class PostgresQuoteRepositoryTest {

  private static final Property PROPERTY =
      new Property(
          new BigDecimal("400000.00"),
          Year.now().getValue() - 20,
          2000,
          "07069",
          ConstructionType.BRICK,
          10,
          0);
  private static final Coverage COVERAGE =
      new Coverage(new BigDecimal("300000.00"), new BigDecimal("1000.00"));

  @Autowired private PostgresQuoteRepository repository;
  @Autowired private JdbcTemplate jdbc;

  // Postgres stores microseconds, so start from a microsecond-aligned instant.
  private final MutableClock clock =
      new MutableClock(Instant.now().truncatedTo(ChronoUnit.MICROS));

  @BeforeEach
  void cleanTable() {
    jdbc.update("DELETE FROM quotes");
  }

  private Quote generatedQuote() {
    Quote quote = new Quote(PROPERTY, COVERAGE, clock);
    quote.generate(new BigDecimal("1500.00"), new BigDecimal("1.045"), new BigDecimal("1567.50"));
    return quote;
  }

  @Test
  void savesAndReloadsEveryField() {
    Quote quote = generatedQuote();

    Quote saved = repository.save(quote);
    Quote loaded = repository.findById(quote.getId()).orElseThrow();

    assertThat(saved.getVersion()).isZero();
    assertThat(loaded.getId()).isEqualTo(quote.getId());
    assertThat(loaded.getProperty()).isEqualTo(PROPERTY);
    assertThat(loaded.getCoverage()).isEqualTo(COVERAGE);
    assertThat(loaded.getBasePremium()).isEqualByComparingTo("1500.00");
    assertThat(loaded.getRiskMultiplier()).isEqualByComparingTo("1.045");
    assertThat(loaded.getAnnualPremium()).isEqualByComparingTo("1567.50");
    assertThat(loaded.getStoredStatus()).isEqualTo(QuoteStatus.GENERATED);
    assertThat(loaded.getCreatedAt()).isEqualTo(quote.getCreatedAt());
    assertThat(loaded.getExpiresAt()).isEqualTo(quote.getExpiresAt());
    assertThat(loaded.getVersion()).isZero();
  }

  @Test
  void savesDraftWithoutPremiums() {
    Quote draft = new Quote(PROPERTY, COVERAGE, clock);

    repository.save(draft);

    Quote loaded = repository.findById(draft.getId()).orElseThrow();
    assertThat(loaded.getStoredStatus()).isEqualTo(QuoteStatus.DRAFT);
    assertThat(loaded.getAnnualPremium()).isNull();
  }

  @Test
  void updateIncrementsVersion() {
    repository.save(generatedQuote());
    Quote loaded = repository.findAll().get(0);

    loaded.accept();
    Quote updated = repository.save(loaded);

    assertThat(updated.getVersion()).isEqualTo(1L);
    assertThat(repository.findById(loaded.getId()).orElseThrow().getStoredStatus())
        .isEqualTo(QuoteStatus.ACCEPTED);
  }

  @Test
  void staleUpdateIsRejectedByOptimisticLocking() {
    UUID id = repository.save(generatedQuote()).getId();
    Quote first = repository.findById(id).orElseThrow();
    Quote second = repository.findById(id).orElseThrow();

    first.accept();
    repository.save(first);
    second.reject();

    assertThatThrownBy(() -> repository.save(second))
        .isInstanceOf(OptimisticLockingFailureException.class);
    Quote stored = repository.findById(id).orElseThrow();
    assertThat(stored.getStoredStatus()).isEqualTo(QuoteStatus.ACCEPTED);
    assertThat(stored.getVersion()).isEqualTo(1L);
  }

  @Test
  void expiredQuoteIsPersistedWithItsStoredStatus() {
    Quote quote = generatedQuote();
    clock.advance(Duration.ofDays(31));

    repository.save(quote);

    String status =
        jdbc.queryForObject("SELECT status FROM quotes WHERE id = ?", String.class, quote.getId());
    assertThat(status).isEqualTo("GENERATED");
  }

  @Test
  void supportsQueriesAndDeletion() {
    Quote first = repository.save(generatedQuote());
    repository.save(generatedQuote());

    assertThat(repository.count()).isEqualTo(2);
    assertThat(repository.findAll()).hasSize(2);
    assertThat(repository.existsById(first.getId())).isTrue();

    assertThat(repository.deleteById(first.getId())).isTrue();
    assertThat(repository.deleteById(first.getId())).isFalse();
    assertThat(repository.existsById(first.getId())).isFalse();
    assertThat(repository.findById(first.getId())).isEmpty();
    assertThat(repository.count()).isEqualTo(1);
  }

  @Test
  void rejectsNullArguments() {
    assertThatThrownBy(() -> repository.save(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> repository.findById(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> repository.deleteById(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> repository.existsById(null)).isInstanceOf(NullPointerException.class);
  }
}
