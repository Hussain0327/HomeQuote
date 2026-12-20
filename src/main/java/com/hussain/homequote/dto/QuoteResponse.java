package com.hussain.homequote.dto;

import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.domain.QuoteStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QuoteResponse(
    UUID id,
    Property property,
    Coverage coverage,
    BigDecimal basePremium,
    BigDecimal riskMultiplier,
    BigDecimal annualPremium,
    BigDecimal monthlyPremium,
    QuoteStatus status,
    Instant createdAt,
    Instant expiresAt) {

  public static QuoteResponse from(Quote quote) {
    return new QuoteResponse(
        quote.getId(),
        quote.getProperty(),
        quote.getCoverage(),
        quote.getBasePremium(),
        quote.getRiskMultiplier(),
        quote.getAnnualPremium(),
        quote.getMonthlyPremium(),
        quote.getStatus(),
        quote.getCreatedAt(),
        quote.getExpiresAt());
  }
}
