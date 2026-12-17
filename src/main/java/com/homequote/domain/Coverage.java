package com.homequote.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable insurance coverage requested for a property.
 *
 * @param coverageAmount maximum amount insured; must be at least 10,000
 * @param deductible amount the customer pays before coverage applies; must not be negative and must
 *     be less than {@code coverageAmount}
 */
public record Coverage(BigDecimal coverageAmount, BigDecimal deductible) {
  // Far smaller amounts round to a zero premium.
  private static final BigDecimal MINIMUM_COVERAGE = new BigDecimal("10000");

  /**
   * Validates the coverage amounts.
   *
   * @throws NullPointerException if either amount is null
   * @throws IllegalArgumentException if either amount is outside its documented range
   */
  public Coverage {
    Objects.requireNonNull(coverageAmount, "Coverage amount is required");
    Objects.requireNonNull(deductible, "Deductible is required");

    if (coverageAmount.compareTo(MINIMUM_COVERAGE) < 0) {
      throw new IllegalArgumentException("Coverage amount must be at least " + MINIMUM_COVERAGE);
    }

    if (deductible.signum() < 0) {
      throw new IllegalArgumentException("Deductible cannot be negative");
    }

    if (deductible.compareTo(coverageAmount) >= 0) {
      throw new IllegalArgumentException("Deductible must be less than coverage amount");
    }
  }
}
