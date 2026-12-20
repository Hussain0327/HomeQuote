package com.hussain.homequote.dto;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record QuoteRequest(
    @NotNull @Positive BigDecimal propertyValue,
    @NotNull @Positive Integer yearBuilt,
    @NotNull @Positive Integer squareFootage,
    @NotBlank @Pattern(regexp = "\\d{5}") String zipCode,
    @NotNull ConstructionType constructionType,
    @NotNull @PositiveOrZero Integer roofAge,
    @NotNull @Min(0) @Max(100) Integer previousClaims,
    @NotNull @DecimalMin("1.00") BigDecimal coverageAmount,
    @NotNull @PositiveOrZero BigDecimal deductible) {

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

  public Coverage toCoverage() {
    return new Coverage(coverageAmount, deductible);
  }
}
