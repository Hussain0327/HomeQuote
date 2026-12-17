package com.homequote.engine;

import com.homequote.domain.ConstructionType;
import com.homequote.domain.Coverage;
import com.homequote.domain.Property;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Calculates home insurance premiums from a property's risk characteristics and its coverage.
 *
 * <p>This class is stateless and safe for use by multiple threads.
 */
public class PremiumCalculator {
  private static final BigDecimal BASE_RATE = new BigDecimal("0.005");
  private static final BigDecimal HIGH_DEDUCTIBLE = new BigDecimal("2500");
  private static final BigDecimal LOW_DEDUCTIBLE = new BigDecimal("1000");
  private static final int OLD_PROPERTY_AGE = 50;
  private static final int OLD_ROOF_AGE = 20;

  /**
   * Returns the annual premium before risk adjustment, which is 0.5% of the coverage amount.
   *
   * @param coverage the requested coverage
   * @return the base premium, rounded half up to two decimal places
   * @throws NullPointerException if {@code coverage} is null
   */
  public BigDecimal calculateBasePremium(Coverage coverage) {
    Objects.requireNonNull(coverage, "Coverage is required");

    return coverage.coverageAmount().multiply(BASE_RATE).setScale(2, RoundingMode.HALF_UP);
  }

  /**
   * Returns the product of every {@link RiskFactor} that applies.
   *
   * <ul>
   *   <li>Property age: surcharge when older than 50 years.
   *   <li>Roof age: surcharge when older than 20 years.
   *   <li>Claims: surcharge compounded once per previous claim.
   *   <li>Construction: surcharge or discount depending on the material.
   *   <li>Deductible: discount at 2,500 or more, surcharge below 1,000.
   * </ul>
   *
   * @param property the property to assess
   * @param coverage the requested coverage
   * @return the unrounded combined multiplier
   * @throws NullPointerException if {@code property} or {@code coverage} is null
   */
  public BigDecimal calculateRiskMultiplier(Property property, Coverage coverage) {
    Objects.requireNonNull(property, "Property is required");
    Objects.requireNonNull(coverage, "Coverage is required");

    return getPropertyAgeFactor(property.age())
        .multiply(getRoofAgeFactor(property.roofAge()))
        .multiply(getClaimsFactor(property.previousClaims()))
        .multiply(getConstructionFactor(property.constructionType()))
        .multiply(getDeductibleFactor(coverage.deductible()));
  }

  /**
   * Returns the base premium multiplied by the risk multiplier.
   *
   * @param property the property to assess
   * @param coverage the requested coverage
   * @return the annual premium, rounded half up to two decimal places
   * @throws NullPointerException if {@code property} or {@code coverage} is null
   */
  public BigDecimal calculateAnnualPremium(Property property, Coverage coverage) {
    BigDecimal basePremium = calculateBasePremium(coverage);
    BigDecimal riskMultiplier = calculateRiskMultiplier(property, coverage);

    return basePremium.multiply(riskMultiplier).setScale(2, RoundingMode.HALF_UP);
  }

  private BigDecimal getPropertyAgeFactor(int age) {
    if (age > OLD_PROPERTY_AGE) {
      return RiskFactor.OLD_PROPERTY.getMultiplier();
    }

    return BigDecimal.ONE;
  }

  private BigDecimal getRoofAgeFactor(int roofAge) {
    if (roofAge > OLD_ROOF_AGE) {
      return RiskFactor.OLD_ROOF.getMultiplier();
    }

    return BigDecimal.ONE;
  }

  private BigDecimal getClaimsFactor(int previousClaims) {
    return RiskFactor.PREVIOUS_CLAIM.getMultiplier().pow(previousClaims);
  }

  private BigDecimal getConstructionFactor(ConstructionType constructionType) {
    return switch (constructionType) {
      case WOOD -> RiskFactor.WOOD_CONSTRUCTION.getMultiplier();
      case BRICK -> RiskFactor.BRICK_CONSTRUCTION.getMultiplier();
      case CONCRETE -> RiskFactor.CONCRETE_CONSTRUCTION.getMultiplier();
      case STEEL -> RiskFactor.STEEL_CONSTRUCTION.getMultiplier();
      case MASONRY -> RiskFactor.MASONRY_CONSTRUCTION.getMultiplier();
    };
  }

  private BigDecimal getDeductibleFactor(BigDecimal deductible) {
    if (deductible.compareTo(HIGH_DEDUCTIBLE) >= 0) {
      return RiskFactor.HIGH_DEDUCTIBLE.getMultiplier();
    }

    if (deductible.compareTo(LOW_DEDUCTIBLE) < 0) {
      return RiskFactor.LOW_DEDUCTIBLE.getMultiplier();
    }

    return BigDecimal.ONE;
  }
}
