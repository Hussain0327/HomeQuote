package com.hussain.homequote.engine;

import java.math.BigDecimal;

public enum RiskFactor {
  OLD_PROPERTY("1.25"),
  OLD_ROOF("1.30"),
  PREVIOUS_CLAIM("1.15"),
  WOOD("1.10"),
  BRICK("0.95"),
  CONCRETE("0.90"),
  STEEL("0.95"),
  MASONRY("0.95"),
  HIGH_DEDUCTIBLE("0.90"),
  LOW_DEDUCTIBLE("1.10");

  private final BigDecimal multiplier;

  RiskFactor(String multiplier) {
    this.multiplier = new BigDecimal(multiplier);
  }

  public BigDecimal getMultiplier() {
    return multiplier;
  }
}
