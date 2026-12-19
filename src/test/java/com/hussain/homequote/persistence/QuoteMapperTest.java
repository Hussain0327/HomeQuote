package com.hussain.homequote.persistence;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.domain.QuoteStatus;
import com.hussain.homequote.testsupport.MutableClock;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import net.jqwik.api.ForAll;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;
import org.junit.jupiter.api.Test;

class QuoteMapperTest {

  private static final Instant START = Instant.parse("2026-06-01T12:00:00Z");
  private static final int CURRENT_YEAR = Year.now().getValue();
  private static final Property PROPERTY =
      new Property(
          new BigDecimal("400000"), CURRENT_YEAR - 20, 2000, "07069", ConstructionType.WOOD, 5, 1);
  private static final Coverage COVERAGE =
      new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));

  private static Quote generatedQuote(Property property, Coverage coverage, Clock clock) {
    Quote quote = new Quote(property, coverage, clock);
    quote.generate(new BigDecimal("1500.00"), new BigDecimal("1.045"), new BigDecimal("1567.50"));
    return quote;
  }

  private static void assertSameQuote(Quote expected, Quote actual) {
    assertAll(
        () -> assertEquals(expected.getId(), actual.getId()),
        () -> assertEquals(expected.getProperty(), actual.getProperty()),
        () -> assertEquals(expected.getCoverage(), actual.getCoverage()),
        () -> assertEquals(expected.getBasePremium(), actual.getBasePremium()),
        () -> assertEquals(expected.getRiskMultiplier(), actual.getRiskMultiplier()),
        () -> assertEquals(expected.getAnnualPremium(), actual.getAnnualPremium()),
        () -> assertEquals(expected.getStoredStatus(), actual.getStoredStatus()),
        () -> assertEquals(expected.getCreatedAt(), actual.getCreatedAt()),
        () -> assertEquals(expected.getExpiresAt(), actual.getExpiresAt()),
        () -> assertEquals(expected.getVersion(), actual.getVersion()));
  }

  @Test
  void generatedQuoteSurvivesRoundTrip() {
    Clock clock = new MutableClock(START);
    Quote quote = generatedQuote(PROPERTY, COVERAGE, clock);

    assertSameQuote(quote, QuoteMapper.toDomain(QuoteMapper.toEntity(quote), clock));
  }

  @Test
  void draftQuoteKeepsNullPremiums() {
    Clock clock = new MutableClock(START);
    Quote quote = new Quote(PROPERTY, COVERAGE, clock);

    QuoteEntity entity = QuoteMapper.toEntity(quote);

    assertAll(
        () -> assertEquals(QuoteStatus.DRAFT, entity.getStatus()),
        () -> assertNull(entity.getBasePremium()),
        () -> assertNull(entity.getRiskMultiplier()),
        () -> assertNull(entity.getAnnualPremium()),
        () -> assertNull(entity.getVersion()));
    assertSameQuote(quote, QuoteMapper.toDomain(entity, clock));
  }

  @Test
  void expiredQuoteIsStoredWithItsUnderlyingStatus() {
    // The database only allows DRAFT/GENERATED/ACCEPTED/REJECTED; EXPIRED is derived from time.
    MutableClock clock = new MutableClock(START);
    Quote quote = generatedQuote(PROPERTY, COVERAGE, clock);
    clock.advance(Duration.ofDays(31));

    assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
    assertEquals(QuoteStatus.GENERATED, QuoteMapper.toEntity(quote).getStatus());
  }

  @Test
  void entityVersionAndClockReachTheDomain() {
    MutableClock clock = new MutableClock(START);
    QuoteEntity entity = QuoteMapper.toEntity(generatedQuote(PROPERTY, COVERAGE, clock));
    QuoteEntity versioned =
        new QuoteEntity(
            entity.getId(),
            entity.getPropertyValue(),
            entity.getYearBuilt(),
            entity.getSquareFootage(),
            entity.getZipCode(),
            entity.getConstructionType(),
            entity.getRoofAge(),
            entity.getPreviousClaims(),
            entity.getCoverageAmount(),
            entity.getDeductible(),
            entity.getBasePremium(),
            entity.getRiskMultiplier(),
            entity.getAnnualPremium(),
            entity.getStatus(),
            entity.getCreatedAt(),
            entity.getExpiresAt(),
            3L);

    Quote restored = QuoteMapper.toDomain(versioned, clock);
    clock.advance(Duration.ofDays(30));

    assertEquals(3L, restored.getVersion());
    assertEquals(QuoteStatus.EXPIRED, restored.getStatus());
  }

  @Test
  void rejectsNullInput() {
    assertThrows(NullPointerException.class, () -> QuoteMapper.toEntity(null));
    assertThrows(
        NullPointerException.class, () -> QuoteMapper.toDomain(null, Clock.systemUTC()));
  }

  @net.jqwik.api.Property
  void anyValidQuoteSurvivesRoundTrip(
      @ForAll @LongRange(min = 1, max = 9_999_999_999_999L) long valueCents,
      @ForAll @IntRange(min = 0, max = 200) int age,
      @ForAll @IntRange(min = 1, max = 50_000) int squareFootage,
      @ForAll @IntRange(min = 0, max = 99_999) int zip,
      @ForAll ConstructionType type,
      @ForAll @IntRange(min = 0, max = 200) int roofSeed,
      @ForAll @IntRange(min = 0, max = 100) int claims,
      @ForAll @LongRange(min = 2, max = 9_999_999_999_999L) long coverageCents) {
    Property property =
        new Property(
            BigDecimal.valueOf(valueCents, 2),
            CURRENT_YEAR - age,
            squareFootage,
            String.format("%05d", zip),
            type,
            roofSeed % (age + 1),
            claims);
    BigDecimal coverageAmount = BigDecimal.valueOf(coverageCents, 2);
    BigDecimal deductible = BigDecimal.valueOf(coverageCents / 2, 2);
    Clock clock = new MutableClock(START);
    Quote quote = generatedQuote(property, new Coverage(coverageAmount, deductible), clock);

    assertSameQuote(quote, QuoteMapper.toDomain(QuoteMapper.toEntity(quote), clock));
  }
}
