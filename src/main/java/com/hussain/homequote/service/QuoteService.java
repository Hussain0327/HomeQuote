package com.hussain.homequote.service;

import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.engine.PremiumCalculator;
import com.hussain.homequote.exception.QuoteNotFoundException;
import com.hussain.homequote.repository.QuoteRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates the quote lifecycle: pricing, persistence and state transitions.
 *
 * <p>Reads run in read-only transactions; every write runs in a single read-write transaction, so
 * a failure anywhere (validation, invalid transition, optimistic-lock conflict) rolls back the
 * whole operation. Domain rule violations surface as {@link IllegalStateException} or {@link
 * IllegalArgumentException}; missing quotes as {@link QuoteNotFoundException}.
 */
@Service
@Transactional(readOnly = true)
public class QuoteService {

  private final QuoteRepository quoteRepository;
  private final PremiumCalculator premiumCalculator;
  private final Clock clock;

  public QuoteService(
      QuoteRepository quoteRepository, PremiumCalculator premiumCalculator, Clock clock) {
    this.quoteRepository = Objects.requireNonNull(quoteRepository);
    this.premiumCalculator = Objects.requireNonNull(premiumCalculator);
    this.clock = Objects.requireNonNull(clock);
  }

  /**
   * Prices and saves a new quote in the generated state.
   *
   * @throws NullPointerException if {@code property} or {@code coverage} is null
   */
  @Transactional
  public Quote createQuote(Property property, Coverage coverage) {
    Quote quote = new Quote(property, coverage, clock);

    BigDecimal basePremium = premiumCalculator.calculateBasePremium(coverage);
    BigDecimal riskMultiplier = premiumCalculator.totalRiskMultiplier(property, coverage);
    BigDecimal annualPremium = premiumCalculator.annualPremium(basePremium, riskMultiplier);
    quote.generate(basePremium, riskMultiplier, annualPremium);

    return quoteRepository.save(quote);
  }

  /**
   * Returns the quote with the given ID, possibly from the cache.
   *
   * <p>The returned quote may be shared between callers, so treat it as read-only. Calls from
   * within this class bypass the cache and always read the current state.
   *
   * @throws QuoteNotFoundException if no such quote exists
   */
  @Cacheable(cacheNames = "quotes", key = "#id", sync = true)
  public Quote getQuote(UUID id) {
    return quoteRepository.findById(id).orElseThrow(() -> new QuoteNotFoundException(id));
  }

  /** Returns all quotes. */
  public List<Quote> listQuotes() {
    return quoteRepository.findAll();
  }

  /**
   * Accepts a generated, unexpired quote.
   *
   * @throws QuoteNotFoundException if no such quote exists
   * @throws IllegalStateException if the quote is not generated or has expired
   */
  @CacheEvict(cacheNames = "quotes", key = "#id")
  @Transactional
  public Quote acceptQuote(UUID id) {
    Quote quote = getQuote(id);
    quote.accept();
    return quoteRepository.save(quote);
  }

  /**
   * Rejects a generated, unexpired quote.
   *
   * @throws QuoteNotFoundException if no such quote exists
   * @throws IllegalStateException if the quote is not generated or has expired
   */
  @CacheEvict(cacheNames = "quotes", key = "#id")
  @Transactional
  public Quote rejectQuote(UUID id) {
    Quote quote = getQuote(id);
    quote.reject();
    return quoteRepository.save(quote);
  }

  /**
   * Deletes a quote.
   *
   * @throws QuoteNotFoundException if no such quote exists
   */
  @CacheEvict(cacheNames = "quotes", key = "#id")
  @Transactional
  public void deleteQuote(UUID id) {
    if (!quoteRepository.deleteById(id)) {
      throw new QuoteNotFoundException(id);
    }
  }
}
