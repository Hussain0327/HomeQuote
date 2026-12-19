package com.hussain.homequote.engine;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class PremiumCalculator {
  private static final BigDecimal BASE_RATE = new BigDecimal("0.005");
  private static final BigDecimal HIGH_DEDUCTIBLE = new BigDecimal("2500");
  private static final BigDecimal LOW_DEDUCTIBLE = new BigDecimal("1000");

  private static final int OLD_PROPERTY_AGE = 50;
  private static final int OLD_ROOF_AGE = 20;
  private static final int MONEY_SCALE = 2;

  public BigDecimal calculateBasePremium(Coverage coverage) {
    Objects.requireNonNull(coverage, "Coverage is required");

    return coverage
        .coverageAmount()
        .multiply(BASE_RATE)
        .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
  }

  private BigDecimal propertyAgeFactor(Property property) {
    return (property.age() >= OLD_PROPERTY_AGE)
        ? RiskFactor.OLD_PROPERTY.getMultiplier()
        : BigDecimal.ONE;
  }

  private BigDecimal roofAgeFactor(Property property) {
    return (property.roofAge() >= OLD_ROOF_AGE)
        ? RiskFactor.OLD_ROOF.getMultiplier()
        : BigDecimal.ONE;
  }

  private BigDecimal constructionFactor(ConstructionType type) {
    return switch (type) {
      case WOOD -> RiskFactor.WOOD.getMultiplier();
      case BRICK -> RiskFactor.BRICK.getMultiplier();
      case CONCRETE -> RiskFactor.CONCRETE.getMultiplier();
      case STEEL -> RiskFactor.STEEL.getMultiplier();
      case MASONRY -> RiskFactor.MASONRY.getMultiplier();
    };
  }

  private BigDecimal claimsFactor(int previousClaims) {
    return RiskFactor.PREVIOUS_CLAIM.getMultiplier().pow(previousClaims);
  }

  private BigDecimal deductibleFactor(Coverage coverage) {
    BigDecimal deductible = coverage.deductible();

    if (deductible.compareTo(HIGH_DEDUCTIBLE) >= 0) {
      return RiskFactor.HIGH_DEDUCTIBLE.getMultiplier();
    }

    if (deductible.compareTo(LOW_DEDUCTIBLE) <= 0) {
      return RiskFactor.LOW_DEDUCTIBLE.getMultiplier();
    }

    return BigDecimal.ONE;
  }

  public BigDecimal totalRiskMultiplier(Property property, Coverage coverage) {
    Objects.requireNonNull(property, "Property is required");
    Objects.requireNonNull(coverage, "Coverage is required");

    return propertyAgeFactor(property)
        .multiply(roofAgeFactor(property))
        .multiply(constructionFactor(property.constructionType()))
        .multiply(claimsFactor(property.previousClaims()))
        .multiply(deductibleFactor(coverage));
  }

  public BigDecimal annualPremium(BigDecimal basePremium, BigDecimal riskMultiplier) {
    Objects.requireNonNull(basePremium, "Base premium is required");
    Objects.requireNonNull(riskMultiplier, "Risk multiplier is required");

    if (basePremium.signum() <= 0) {
      throw new IllegalArgumentException("Base premium must be positive");
    }

    if (riskMultiplier.signum() <= 0) {
      throw new IllegalArgumentException("Risk multiplier must be positive");
    }

    return basePremium.multiply(riskMultiplier).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
  }
}
