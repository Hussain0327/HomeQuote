package com.hussain.homequote.persistence;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.QuoteStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quotes")
public class QuoteEntity {

  @Id
  @Column(nullable = false, updatable = false)
  private UUID id;

  @Column(name = "property_value", nullable = false, precision = 15, scale = 2)
  private BigDecimal propertyValue;

  @Column(name = "year_built", nullable = false)
  private int yearBuilt;

  @Column(name = "square_footage", nullable = false)
  private int squareFootage;

  @Column(name = "zip_code", nullable = false, length = 5)
  private String zipCode;

  @Enumerated(EnumType.STRING)
  @Column(name = "construction_type", nullable = false, length = 20)
  private ConstructionType constructionType;

  @Column(name = "roof_age", nullable = false)
  private int roofAge;

  @Column(name = "previous_claims", nullable = false)
  private int previousClaims;

  @Column(name = "coverage_amount", nullable = false, precision = 15, scale = 2)
  private BigDecimal coverageAmount;

  @Column(nullable = false, precision = 15, scale = 2)
  private BigDecimal deductible;

  @Column(name = "base_premium", precision = 15, scale = 2)
  private BigDecimal basePremium;

  @Column(name = "risk_multiplier", columnDefinition = "NUMERIC")
  private BigDecimal riskMultiplier;

  @Column(name = "annual_premium", precision = 21, scale = 2)
  private BigDecimal annualPremium;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private QuoteStatus status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "expires_at", nullable = false, updatable = false)
  private Instant expiresAt;

  @Version
  @Column(nullable = false)
  private Long version;

  protected QuoteEntity() {}

  QuoteEntity(
      UUID id,
      BigDecimal propertyValue,
      int yearBuilt,
      int squareFootage,
      String zipCode,
      ConstructionType constructionType,
      int roofAge,
      int previousClaims,
      BigDecimal coverageAmount,
      BigDecimal deductible,
      BigDecimal basePremium,
      BigDecimal riskMultiplier,
      BigDecimal annualPremium,
      QuoteStatus status,
      Instant createdAt,
      Instant expiresAt,
      Long version) {

    this.id = id;
    this.propertyValue = propertyValue;
    this.yearBuilt = yearBuilt;
    this.squareFootage = squareFootage;
    this.zipCode = zipCode;
    this.constructionType = constructionType;
    this.roofAge = roofAge;
    this.previousClaims = previousClaims;
    this.coverageAmount = coverageAmount;
    this.deductible = deductible;
    this.basePremium = basePremium;
    this.riskMultiplier = riskMultiplier;
    this.annualPremium = annualPremium;
    this.status = status;
    this.createdAt = createdAt;
    this.expiresAt = expiresAt;
    this.version = version;
  }

  public UUID getId() {
    return id;
  }

  public BigDecimal getPropertyValue() {
    return propertyValue;
  }

  public int getYearBuilt() {
    return yearBuilt;
  }

  public int getSquareFootage() {
    return squareFootage;
  }

  public String getZipCode() {
    return zipCode;
  }

  public ConstructionType getConstructionType() {
    return constructionType;
  }

  public int getRoofAge() {
    return roofAge;
  }

  public int getPreviousClaims() {
    return previousClaims;
  }

  public BigDecimal getCoverageAmount() {
    return coverageAmount;
  }

  public BigDecimal getDeductible() {
    return deductible;
  }

  public BigDecimal getBasePremium() {
    return basePremium;
  }

  public BigDecimal getRiskMultiplier() {
    return riskMultiplier;
  }

  public BigDecimal getAnnualPremium() {
    return annualPremium;
  }

  public QuoteStatus getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public Long getVersion() {
    return version;
  }
}
