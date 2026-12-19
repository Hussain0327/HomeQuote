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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class QuoteServiceIntegrationTest {

  private static final Property PROPERTY =
      new Property(
          new BigDecimal("400000"),
          Year.now().getValue() - 20,
          2000,
          "07069",
          ConstructionType.BRICK,
          10,
          0);
  private static final Coverage COVERAGE =
      new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));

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
  @Autowired private TransactionTemplate transactionTemplate;

  private ExecutorService executor;

  @BeforeEach
  void setUp() {
    jdbc.update("DELETE FROM quotes");
    clock.set(Instant.now().truncatedTo(ChronoUnit.MICROS));
    executor = Executors.newFixedThreadPool(2);
  }

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
  }

  private Quote stored(UUID id) {
    return repository.findById(id).orElseThrow();
  }

  @Test
  void createPricesAndPersistsQuote() {
    Quote created = service.createQuote(PROPERTY, COVERAGE);

    Quote loaded = stored(created.getId());
    assertThat(loaded.getStoredStatus()).isEqualTo(QuoteStatus.GENERATED);
    assertThat(loaded.getAnnualPremium()).isEqualByComparingTo("1567.50");
    assertThat(loaded.getVersion()).isZero();
  }

  @Test
  void acceptAndRejectArePersisted() {
    UUID accepted = service.createQuote(PROPERTY, COVERAGE).getId();
    UUID rejected = service.createQuote(PROPERTY, COVERAGE).getId();

    service.acceptQuote(accepted);
    service.rejectQuote(rejected);

    assertThat(stored(accepted).getStoredStatus()).isEqualTo(QuoteStatus.ACCEPTED);
    assertThat(stored(accepted).getVersion()).isEqualTo(1L);
    assertThat(stored(rejected).getStoredStatus()).isEqualTo(QuoteStatus.REJECTED);
    assertThat(service.listQuotes()).hasSize(2);
  }

  @Test
  void illegalTransitionLeavesRowUntouched() {
    UUID id = service.createQuote(PROPERTY, COVERAGE).getId();
    service.acceptQuote(id);

    assertThatThrownBy(() -> service.rejectQuote(id)).isInstanceOf(IllegalStateException.class);

    assertThat(stored(id).getStoredStatus()).isEqualTo(QuoteStatus.ACCEPTED);
    assertThat(stored(id).getVersion()).isEqualTo(1L);
  }

  @Test
  void expiredQuoteCannotBeAccepted() {
    UUID id = service.createQuote(PROPERTY, COVERAGE).getId();
    clock.advance(Duration.ofDays(30));

    assertThatThrownBy(() -> service.acceptQuote(id)).isInstanceOf(IllegalStateException.class);

    assertThat(service.getQuote(id).getStatus()).isEqualTo(QuoteStatus.EXPIRED);
    assertThat(stored(id).getStoredStatus()).isEqualTo(QuoteStatus.GENERATED);
  }

  @Test
  void missingQuotesRaiseNotFound() {
    UUID id = UUID.randomUUID();

    assertThatThrownBy(() -> service.getQuote(id)).isInstanceOf(QuoteNotFoundException.class);
    assertThatThrownBy(() -> service.acceptQuote(id)).isInstanceOf(QuoteNotFoundException.class);
    assertThatThrownBy(() -> service.rejectQuote(id)).isInstanceOf(QuoteNotFoundException.class);
    assertThatThrownBy(() -> service.deleteQuote(id)).isInstanceOf(QuoteNotFoundException.class);
  }

  @Test
  void deleteRemovesQuote() {
    UUID id = service.createQuote(PROPERTY, COVERAGE).getId();

    service.deleteQuote(id);

    assertThat(repository.existsById(id)).isFalse();
  }

  @Test
  void databaseFailureRollsBackTheWholeOperation() {
    // The service call joins the outer transaction; a later constraint violation undoes it.
    assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    status -> {
                      service.createQuote(PROPERTY, COVERAGE);
                      jdbc.update("UPDATE quotes SET status = 'EXPIRED'");
                    }))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThat(repository.count()).isZero();
  }

  @Test
  void businessFailureRollsBackTheWholeOperation() {
    assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    status -> {
                      UUID id = service.createQuote(PROPERTY, COVERAGE).getId();
                      service.acceptQuote(id);
                      service.rejectQuote(id);
                    }))
        .isInstanceOf(IllegalStateException.class);

    assertThat(repository.count()).isZero();
  }

  @RepeatedTest(5)
  void concurrentAcceptAndRejectHaveExactlyOneWinner()
      throws InterruptedException, ExecutionException {
    UUID id = service.createQuote(PROPERTY, COVERAGE).getId();
    CountDownLatch start = new CountDownLatch(1);
    Function<Callable<Quote>, Callable<Quote>> gated =
        action ->
            () -> {
              start.await();
              return action.call();
            };

    List<Future<Quote>> futures = new ArrayList<>();
    futures.add(executor.submit(gated.apply(() -> service.acceptQuote(id))));
    futures.add(executor.submit(gated.apply(() -> service.rejectQuote(id))));
    start.countDown();

    List<QuoteStatus> winners = new ArrayList<>();
    for (Future<Quote> future : futures) {
      try {
        winners.add(future.get().getStoredStatus());
      } catch (ExecutionException e) {
        // The loser either hit the version check or saw the quote already decided.
        assertThat(e.getCause())
            .isInstanceOfAny(OptimisticLockingFailureException.class, IllegalStateException.class);
      }
    }

    assertThat(winners).hasSize(1);
    Quote finalState = stored(id);
    assertThat(finalState.getStoredStatus()).isEqualTo(winners.get(0));
    assertThat(finalState.getVersion()).isEqualTo(1L);
  }
}
