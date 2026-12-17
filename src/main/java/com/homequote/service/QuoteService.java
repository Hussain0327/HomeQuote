package com.homequote.service;

import com.homequote.domain.Coverage;
import com.homequote.domain.Property;
import com.homequote.domain.Quote;
import com.homequote.engine.PremiumCalculator;
import com.homequote.exception.QuoteNotFoundException;
import com.homequote.repository.QuoteRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Creates, prices and manages quotes, and is the entry point for quote use cases. */
public class QuoteService {
  private final QuoteRepository repository;
  private final PremiumCalculator calculator;

  /**
   * Creates a service that stores quotes in {@code repository} and prices them with {@code
   * calculator}.
   *
   * @throws NullPointerException if either argument is null
   */
  public QuoteService(QuoteRepository repository, PremiumCalculator calculator) {
    this.repository = Objects.requireNonNull(repository, "Repository is required");
    this.calculator = Objects.requireNonNull(calculator, "Calculator is required");
  }

  /**
   * Creates, prices and stores a quote.
   *
   * @param property the property to insure
   * @param coverage the requested coverage
   * @return the stored quote, in the generated state
   * @throws NullPointerException if {@code property} or {@code coverage} is null
   */
  public Quote createQuote(Property property, Coverage coverage) {
    Quote quote = new Quote(property, coverage);

    BigDecimal basePremium = calculator.calculateBasePremium(coverage);
    BigDecimal riskMultiplier = calculator.calculateRiskMultiplier(property, coverage);
    BigDecimal annualPremium = calculator.calculateAnnualPremium(property, coverage);

    quote.generate(basePremium, riskMultiplier, annualPremium);

    return repository.save(quote);
  }

  /**
   * Returns the quote stored under the given ID.
   *
   * @throws NullPointerException if {@code id} is null
   * @throws QuoteNotFoundException if no quote is stored under {@code id}
   */
  public Quote getQuote(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return repository.findById(id).orElseThrow(() -> new QuoteNotFoundException(id));
  }

  /** Returns every stored quote, in no particular order. */
  public List<Quote> getAllQuotes() {
    return repository.findAll();
  }

  /**
   * Accepts the quote stored under the given ID.
   *
   * @return the accepted quote
   * @throws NullPointerException if {@code id} is null
   * @throws QuoteNotFoundException if no quote is stored under {@code id}
   * @throws IllegalStateException if the quote is not generated or has expired
   */
  public Quote acceptQuote(UUID id) {
    Quote quote = getQuote(id);

    quote.accept();

    return repository.save(quote);
  }

  /**
   * Rejects the quote stored under the given ID.
   *
   * @return the rejected quote
   * @throws NullPointerException if {@code id} is null
   * @throws QuoteNotFoundException if no quote is stored under {@code id}
   * @throws IllegalStateException if the quote is not generated or has expired
   */
  public Quote rejectQuote(UUID id) {
    Quote quote = getQuote(id);

    quote.reject();

    return repository.save(quote);
  }

  /**
   * Deletes the quote stored under the given ID.
   *
   * @throws NullPointerException if {@code id} is null
   * @throws QuoteNotFoundException if no quote is stored under {@code id}
   */
  public void deleteQuote(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    if (!repository.deleteById(id)) {
      throw new QuoteNotFoundException(id);
    }
  }

  /**
   * Returns whether a quote is stored under the given ID.
   *
   * @throws NullPointerException if {@code id} is null
   */
  public boolean quoteExists(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return repository.existsById(id);
  }

  /** Returns the number of stored quotes. */
  public long countQuotes() {
    return repository.count();
  }
}
