package com.hussain.homequote.persistence;

import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import java.time.Clock;
import java.util.Objects;

final class QuoteMapper {

  private QuoteMapper() {}

  static QuoteEntity toEntity(Quote quote) {
    Objects.requireNonNull(quote, "Quote is required");

    Property property = quote.getProperty();
    Coverage coverage = quote.getCoverage();

    return new QuoteEntity(
        quote.getId(),
        property.propertyValue(),
        property.yearBuilt(),
        property.squareFootage(),
        property.zipCode(),
        property.constructionType(),
        property.roofAge(),
        property.previousClaims(),
        coverage.coverageAmount(),
        coverage.deductible(),
        quote.getBasePremium(),
        quote.getRiskMultiplier(),
        quote.getAnnualPremium(),
        quote.getStoredStatus(),
        quote.getCreatedAt(),
        quote.getExpiresAt(),
        quote.getVersion());
  }

  static Quote toDomain(QuoteEntity entity, Clock clock) {
    Objects.requireNonNull(entity, "Quote entity is required");

    Property property =
        new Property(
            entity.getPropertyValue(),
            entity.getYearBuilt(),
            entity.getSquareFootage(),
            entity.getZipCode(),
            entity.getConstructionType(),
            entity.getRoofAge(),
            entity.getPreviousClaims());

    Coverage coverage = new Coverage(entity.getCoverageAmount(), entity.getDeductible());

    return Quote.restore(
        entity.getId(),
        property,
        coverage,
        entity.getBasePremium(),
        entity.getRiskMultiplier(),
        entity.getAnnualPremium(),
        entity.getStatus(),
        entity.getCreatedAt(),
        entity.getExpiresAt(),
        entity.getVersion(),
        clock);
  }
}
