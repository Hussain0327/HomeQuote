package com.hussain.homequote.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.domain.QuoteStatus;
import com.hussain.homequote.engine.PremiumCalculator;
import com.hussain.homequote.exception.QuoteNotFoundException;
import com.hussain.homequote.repository.QuoteRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QuoteServiceTest {

  private static final Property PROPERTY =
      new Property(new BigDecimal("400000"), 2000, 2000, "10001", ConstructionType.BRICK, 10, 0);
  private static final Coverage COVERAGE =
      new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));

  private QuoteRepository repository;
  private QuoteService service;

  @BeforeEach
  void setUp() {
    repository = mock(QuoteRepository.class);
    when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    service = new QuoteService(repository, new PremiumCalculator(), Clock.systemUTC());
  }

  @Test
  void createQuotePricesAndSavesGeneratedQuote() {
    Quote quote = service.createQuote(PROPERTY, COVERAGE);

    // 300000 * 0.005 = 1500.00; brick 0.95 * low deductible 1.10 = 1.045.
    assertThat(quote.getStatus()).isEqualTo(QuoteStatus.GENERATED);
    assertThat(quote.getBasePremium()).isEqualByComparingTo("1500.00");
    assertThat(quote.getAnnualPremium()).isEqualByComparingTo("1567.50");
    verify(repository).save(quote);
  }

  @Test
  void acceptQuoteTransitionsAndSaves() {
    Quote quote = service.createQuote(PROPERTY, COVERAGE);
    when(repository.findById(quote.getId())).thenReturn(Optional.of(quote));

    assertThat(service.acceptQuote(quote.getId()).getStatus()).isEqualTo(QuoteStatus.ACCEPTED);
  }

  @Test
  void acceptingTwiceFailsWithoutSaving() {
    Quote quote = service.createQuote(PROPERTY, COVERAGE);
    quote.accept();
    when(repository.findById(quote.getId())).thenReturn(Optional.of(quote));
    clearInvocations(repository);

    assertThatThrownBy(() -> service.acceptQuote(quote.getId()))
        .isInstanceOf(IllegalStateException.class);
    verify(repository, never()).save(quote);
  }

  @Test
  void missingQuoteThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(repository.findById(id)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getQuote(id))
        .isInstanceOf(QuoteNotFoundException.class)
        .hasMessageContaining(id.toString());
    assertThatThrownBy(() -> service.deleteQuote(id)).isInstanceOf(QuoteNotFoundException.class);
  }
}
