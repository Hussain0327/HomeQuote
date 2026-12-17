package com.homequote.dto;

import com.homequote.domain.Quote;
import com.homequote.domain.QuoteStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * JSON response body describing a generated quote.
 *
 * @param id unique quote ID
 * @param basePremium annual premium before risk adjustment
 * @param riskMultiplier combined risk multiplier
 * @param annualPremium risk-adjusted annual premium
 * @param monthlyPremium one twelfth of the annual premium
 * @param status current lifecycle status, including expiry
 * @param createdAt when the quote was created
 * @param expiresAt when the quote expires
 */
public record QuoteResponse(
    UUID id,
    BigDecimal basePremium,
    BigDecimal riskMultiplier,
    BigDecimal annualPremium,
    BigDecimal monthlyPremium,
    QuoteStatus status,
    LocalDateTime createdAt,
    LocalDateTime expiresAt) {

  /**
   * Creates a response from a quote.
   *
   * @param quote a quote that has been generated
   * @return the response
   * @throws NullPointerException if {@code quote} is null
   * @throws IllegalStateException if {@code quote} has not been generated
   */
  public static QuoteResponse from(Quote quote) {
    Objects.requireNonNull(quote, "Quote is required");

    return new QuoteResponse(
        quote.getId(),
        quote.getBasePremium(),
        quote.getRiskMultiplier(),
        quote.getAnnualPremium(),
        quote.getMonthlyPremium(),
        quote.getStatus(),
        quote.getCreatedAt(),
        quote.getExpiresAt());
  }
}
