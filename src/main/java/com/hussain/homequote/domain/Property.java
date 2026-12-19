package com.hussain.homequote.domain;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Objects;

public record Property(
    BigDecimal propertyValue,
    int yearBuilt,
    int squareFootage,
    String zipCode,
    ConstructionType constructionType,
    int roofAge,
    int previousClaims) {

  public Property {
    Objects.requireNonNull(propertyValue, "Property value cannot be null");
    Objects.requireNonNull(zipCode, "ZIP code cannot be null");
    Objects.requireNonNull(constructionType, "Construction type cannot be null");

    int currentYear = Year.now().getValue();

    if (propertyValue.signum() <= 0) {
      throw new IllegalArgumentException("Property value must be positive");
    }

    if (yearBuilt < 1 || yearBuilt > currentYear) {
      throw new IllegalArgumentException("Invalid year built");
    }

    if (squareFootage <= 0) {
      throw new IllegalArgumentException("Square footage must be positive");
    }

    if (!zipCode.matches("\\d{5}")) {
      throw new IllegalArgumentException("ZIP code must contain exactly 5 digits");
    }

    if (roofAge < 0 || roofAge > currentYear - yearBuilt) {
      throw new IllegalArgumentException("Invalid roof age");
    }

    if (previousClaims < 0 || previousClaims > 100) {
      throw new IllegalArgumentException("Previous claims must be between 0 and 100");
    }
  }

  public int age() {
    return Year.now().getValue() - yearBuilt;
  }
}
