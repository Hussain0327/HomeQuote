package com.homequote.engine;

import java.math.BigDecimal;

/**
 * Risk characteristics that adjust a premium, each with its multiplier.
 *
 * <p>A multiplier above 1 raises the premium and a multiplier below 1 lowers it. {@link
 * PremiumCalculator} decides when each factor applies.
 */
public enum RiskFactor {
  /** Surcharge for an old property. */
  OLD_PROPERTY("1.25"),
  /** Surcharge for an old roof. */
  OLD_ROOF("1.30"),
  /** Surcharge applied once for each previous claim. */
  PREVIOUS_CLAIM("1.15"),
  /** Surcharge for wood construction. */
  WOOD_CONSTRUCTION("1.10"),
  /** Discount for brick construction. */
  BRICK_CONSTRUCTION("0.95"),
  /** Discount for concrete construction. */
  CONCRETE_CONSTRUCTION("0.90"),
  /** Discount for steel construction. */
  STEEL_CONSTRUCTION("0.95"),
  /** Discount for masonry construction. */
  MASONRY_CONSTRUCTION("0.95"),
  /** Discount for a high deductible. */
  HIGH_DEDUCTIBLE("0.90"),
  /** Surcharge for a low deductible. */
  LOW_DEDUCTIBLE("1.10");

  private final BigDecimal multiplier;

  RiskFactor(String multiplier) {
    this.multiplier = new BigDecimal(multiplier);
  }

  /** Returns the amount by which this factor multiplies the premium. */
  public BigDecimal getMultiplier() {
    return multiplier;
  }
}
