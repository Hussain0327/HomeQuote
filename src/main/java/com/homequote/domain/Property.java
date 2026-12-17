package com.homequote.domain;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Objects;

/**
 * Immutable description of a property to be insured.
 *
 * @param propertyValue market value of the property; must be positive
 * @param yearBuilt year of construction; must be positive and not in the future
 * @param squareFootage floor area in square feet; must be positive
 * @param zipCode five-digit US ZIP code
 * @param constructionType primary construction material
 * @param roofAge age of the roof in years; must not be negative or exceed the property's age
 * @param previousClaims number of prior insurance claims; must not be negative
 */
public record Property(
    BigDecimal propertyValue,
    int yearBuilt,
    int squareFootage,
    String zipCode,
    ConstructionType constructionType,
    int roofAge,
    int previousClaims) {
  /**
   * Validates the property's characteristics.
   *
   * @throws NullPointerException if {@code propertyValue}, {@code zipCode}, or {@code
   *     constructionType} is null
   * @throws IllegalArgumentException if any value is outside its documented range
   */
  public Property {
    Objects.requireNonNull(propertyValue, "Property value is required");
    Objects.requireNonNull(zipCode, "ZIP code is required");
    Objects.requireNonNull(constructionType, "Construction type is required");

    int currentYear = Year.now().getValue();

    if (propertyValue.signum() <= 0) {
      throw new IllegalArgumentException("Property value must be positive");
    }

    if (yearBuilt <= 0 || yearBuilt > currentYear) {
      throw new IllegalArgumentException("Invalid year built");
    }

    if (squareFootage <= 0) {
      throw new IllegalArgumentException("Invalid square footage");
    }

    if (!zipCode.matches("\\d{5}")) {
      throw new IllegalArgumentException("Invalid ZIP code");
    }

    if (roofAge < 0 || roofAge > currentYear - yearBuilt) {
      throw new IllegalArgumentException("Invalid roof age");
    }

    if (previousClaims < 0) {
      throw new IllegalArgumentException("Invalid previous claims");
    }
  }

  /** Returns the property's age in years, based on the current calendar year. */
  public int age() {
    return Year.now().getValue() - yearBuilt;
  }
}
