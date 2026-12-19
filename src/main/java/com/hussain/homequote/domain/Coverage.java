package com.hussain.homequote.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record Coverage(BigDecimal coverageAmount, BigDecimal deductible) {

  public Coverage {
    Objects.requireNonNull(coverageAmount, "Coverage amount cannot be null");
    Objects.requireNonNull(deductible, "Deductible cannot be null");

    if (coverageAmount.signum() <= 0) {
      throw new IllegalArgumentException("Coverage amount must be positive");
    }

    if (deductible.signum() < 0) {
      throw new IllegalArgumentException("Deductible cannot be negative");
    }

    if (deductible.compareTo(coverageAmount) >= 0) {
      throw new IllegalArgumentException("Deductible must be less than coverage amount");
    }
  }
}
