package com.homequote.dto;

import com.homequote.domain.ConstructionType;
import com.homequote.domain.Coverage;
import com.homequote.domain.Property;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * JSON request body for creating a quote.
 *
 * <p>The annotations only check that each field is present. Ranges and formats are checked by
 * {@link Property} and {@link Coverage}, which throw {@link IllegalArgumentException}.
 *
 * @param propertyValue market value of the property
 * @param yearBuilt year of construction
 * @param squareFootage floor area in square feet
 * @param zipCode five-digit US ZIP code
 * @param constructionType primary construction material
 * @param roofAge age of the roof in years
 * @param previousClaims number of prior insurance claims
 * @param coverageAmount maximum amount insured
 * @param deductible amount the customer pays before coverage applies
 */
public record QuoteRequest(
    @NotNull BigDecimal propertyValue,
    @NotNull Integer yearBuilt,
    @NotNull Integer squareFootage,
    @NotNull String zipCode,
    @NotNull ConstructionType constructionType,
    @NotNull Integer roofAge,
    @NotNull Integer previousClaims,
    @NotNull BigDecimal coverageAmount,
    @NotNull BigDecimal deductible) {

  /**
   * Returns the property described by this request.
   *
   * @throws NullPointerException if a required field is null
   * @throws IllegalArgumentException if a value is outside its valid range
   */
  public Property toProperty() {
    return new Property(
        propertyValue,
        yearBuilt,
        squareFootage,
        zipCode,
        constructionType,
        roofAge,
        previousClaims);
  }

  /**
   * Returns the coverage described by this request.
   *
   * @throws NullPointerException if a required field is null
   * @throws IllegalArgumentException if an amount is outside its valid range
   */
  public Coverage toCoverage() {
    return new Coverage(coverageAmount, deductible);
  }
}
