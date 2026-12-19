package com.hussain.homequote.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

/**
 * A home insurance quote for a {@link Property} and its requested {@link Coverage}.
 *
 * <p>A quote starts as a {@linkplain QuoteStatus#DRAFT draft}, receives its premiums through {@link
 * #generate}, and is then either {@linkplain #accept accepted} or {@linkplain #reject rejected}. A
 * quote that has not been accepted or rejected expires 30 days after it was created.
 *
 * <p>This class is mutable and not thread-safe.
 */
public class Quote {
  private final UUID id;
  private final Property property;
  private final Coverage coverage;
  private final Clock clock;
  private final Instant createdAt;
  private final Instant expiresAt;

  private BigDecimal basePremium;
  private BigDecimal riskMultiplier;
  private BigDecimal annualPremium;
  private QuoteStatus status;
  private final Long version;

  /**
   * Creates a draft quote with a random ID that expires 30 days from now.
   *
   * @param property the property to insure
   * @param coverage the requested coverage
   * @throws NullPointerException if {@code property} or {@code coverage} is null
   */
  public Quote(Property property, Coverage coverage) {
    this(property, coverage, Clock.systemUTC());
  }

  public Quote(Property property, Coverage coverage, Clock clock) {
    this.id = UUID.randomUUID();
    this.property = Objects.requireNonNull(property, "Property is required");
    this.coverage = Objects.requireNonNull(coverage, "Coverage is required");
    this.clock = Objects.requireNonNull(clock, "Clock is required");
    this.status = QuoteStatus.DRAFT;
    this.createdAt = clock.instant();
    this.expiresAt = createdAt.plus(30, ChronoUnit.DAYS);
    this.version = null;
  }

  private Quote(
      UUID id,
      Property property,
      Coverage coverage,
      BigDecimal basePremium,
      BigDecimal riskMultiplier,
      BigDecimal annualPremium,
      QuoteStatus status,
      Instant createdAt,
      Instant expiresAt,
      Long version,
      Clock clock) {
    this.id = Objects.requireNonNull(id, "ID is required");
    this.property = Objects.requireNonNull(property, "Property is required");
    this.coverage = Objects.requireNonNull(coverage, "Coverage is required");
    this.clock = Objects.requireNonNull(clock, "Clock is required");
    this.basePremium = basePremium;
    this.riskMultiplier = riskMultiplier;
    this.annualPremium = annualPremium;
    this.status = Objects.requireNonNull(status, "Status is required");
    this.createdAt = Objects.requireNonNull(createdAt, "Created at is required");
    this.expiresAt = Objects.requireNonNull(expiresAt, "Expires at is required");
    this.version = version;
  }

  /**
   * Rebuilds a quote from persisted state without re-running lifecycle validation.
   *
   * <p>Intended for the persistence layer only; {@code status} is the stored status, not the
   * effective one reported by {@link #getStatus}.
   */
  public static Quote restore(
      UUID id,
      Property property,
      Coverage coverage,
      BigDecimal basePremium,
      BigDecimal riskMultiplier,
      BigDecimal annualPremium,
      QuoteStatus status,
      Instant createdAt,
      Instant expiresAt,
      Long version,
      Clock clock) {
    return new Quote(
        id,
        property,
        coverage,
        basePremium,
        riskMultiplier,
        annualPremium,
        status,
        createdAt,
        expiresAt,
        version,
        clock);
  }

  /** Returns the stored status, without deriving {@link QuoteStatus#EXPIRED} from the clock. */
  public QuoteStatus getStoredStatus() {
    return status;
  }

  /** Returns the optimistic-locking version, or null if this quote has never been persisted. */
  public Long getVersion() {
    return version;
  }

  /** Returns the unique ID of this quote. */
  public UUID getId() {
    return id;
  }

  /** Returns the property being insured. */
  public Property getProperty() {
    return property;
  }

  /** Returns the requested coverage. */
  public Coverage getCoverage() {
    return coverage;
  }

  /** Returns the annual premium before risk adjustment, or null if not yet generated. */
  public BigDecimal getBasePremium() {
    return basePremium;
  }

  /** Returns the combined risk multiplier, or null if not yet generated. */
  public BigDecimal getRiskMultiplier() {
    return riskMultiplier;
  }

  /** Returns the risk-adjusted annual premium, or null if not yet generated. */
  public BigDecimal getAnnualPremium() {
    return annualPremium;
  }

  /**
   * Returns the current status of this quote.
   *
   * <p>A draft or generated quote that has passed its expiration time is reported as {@link
   * QuoteStatus#EXPIRED}. Accepted and rejected quotes never expire.
   */
  public QuoteStatus getStatus() {
    if ((status == QuoteStatus.DRAFT || status == QuoteStatus.GENERATED) && isExpired()) {
      return QuoteStatus.EXPIRED;
    }

    return status;
  }

  /** Returns when this quote was created, in the system default time zone. */
  public Instant getCreatedAt() {
    return createdAt;
  }

  /** Returns when this quote expires, in the system default time zone. */
  public Instant getExpiresAt() {
    return expiresAt;
  }

  /**
   * Returns one twelfth of the annual premium, rounded half up to two decimal places.
   *
   * @throws IllegalStateException if this quote has not been generated
   */
  public BigDecimal getMonthlyPremium() {
    if (annualPremium == null) {
      throw new IllegalStateException("Quote has not been generated");
    }

    return annualPremium.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
  }

  /**
   * Sets the premiums and moves this quote from draft to generated.
   *
   * @param basePremium the annual premium before risk adjustment; must be positive
   * @param riskMultiplier the combined risk multiplier; must be positive
   * @param annualPremium the risk-adjusted annual premium; must be positive
   * @throws IllegalStateException if this quote is not a draft or has expired
   * @throws NullPointerException if any argument is null
   * @throws IllegalArgumentException if any argument is not positive
   */
  public void generate(
      BigDecimal basePremium, BigDecimal riskMultiplier, BigDecimal annualPremium) {

    if (status != QuoteStatus.DRAFT) {
      throw new IllegalStateException("Only draft quotes can be generated");
    }

    if (isExpired()) {
      throw new IllegalStateException("Quote has expired");
    }

    Objects.requireNonNull(basePremium, "Base premium is required");
    Objects.requireNonNull(riskMultiplier, "Risk multiplier is required");
    Objects.requireNonNull(annualPremium, "Annual premium is required");

    if (basePremium.signum() <= 0) {
      throw new IllegalArgumentException("Base premium must be positive");
    }

    if (riskMultiplier.signum() <= 0) {
      throw new IllegalArgumentException("Risk multiplier must be positive");
    }

    if (annualPremium.signum() <= 0) {
      throw new IllegalArgumentException("Annual premium must be positive");
    }

    this.basePremium = basePremium;
    this.riskMultiplier = riskMultiplier;
    this.annualPremium = annualPremium;
    this.status = QuoteStatus.GENERATED;
  }

  /**
   * Returns whether the expiration time has been reached.
   *
   * <p>This considers only the time, so it can return true for an accepted or rejected quote. Use
   * {@link #getStatus} for the effective lifecycle state.
   */
  public boolean isExpired() {
    return !clock.instant().isBefore(expiresAt);
  }

  private void validateGeneratedQuote() {
    if (status != QuoteStatus.GENERATED) {
      throw new IllegalStateException("Quote must be generated");
    }

    if (isExpired()) {
      throw new IllegalStateException("Quote has expired");
    }
  }

  /**
   * Accepts this quote.
   *
   * @throws IllegalStateException if this quote is not in the generated state or has expired
   */
  public void accept() {
    validateGeneratedQuote();
    this.status = QuoteStatus.ACCEPTED;
  }

  /**
   * Rejects this quote.
   *
   * @throws IllegalStateException if this quote is not in the generated state or has expired
   */
  public void reject() {
    validateGeneratedQuote();
    this.status = QuoteStatus.REJECTED;
  }
}
