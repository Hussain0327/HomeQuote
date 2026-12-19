package com.hussain.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hussain.homequote.testsupport.MutableClock;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.UUID;
import java.util.function.Consumer;
import net.jqwik.api.ForAll;
import net.jqwik.api.constraints.LongRange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class QuoteTest {

  private static final Instant START = Instant.parse("2026-06-01T12:00:00Z");
  private static final Duration VALIDITY = Duration.ofDays(30);
  private static final Class<NullPointerException> NPE = NullPointerException.class;
  private static final BigDecimal BASE = new BigDecimal("1500.00");
  private static final BigDecimal MULTIPLIER = new BigDecimal("1.045");
  private static final BigDecimal ANNUAL = new BigDecimal("1567.50");

  private static final Property PROPERTY =
      new Property(
          new BigDecimal("400000"),
          Year.now().getValue() - 20,
          2000,
          "10001",
          ConstructionType.BRICK,
          10,
          0);
  private static final Coverage COVERAGE =
      new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));

  private MutableClock clock;

  @BeforeEach
  void setUp() {
    clock = new MutableClock(START);
  }

  private Quote draft() {
    return new Quote(PROPERTY, COVERAGE, clock);
  }

  private Quote generated() {
    Quote quote = draft();
    quote.generate(BASE, MULTIPLIER, ANNUAL);
    return quote;
  }

  @Test
  void newQuoteIsDraftThatExpiresInThirtyDays() {
    Quote quote = draft();

    assertAll(
        () -> assertNotNull(quote.getId()),
        () -> assertEquals(QuoteStatus.DRAFT, quote.getStatus()),
        () -> assertEquals(START, quote.getCreatedAt()),
        () -> assertEquals(START.plus(VALIDITY), quote.getExpiresAt()),
        () -> assertNull(quote.getBasePremium()),
        () -> assertNull(quote.getRiskMultiplier()),
        () -> assertNull(quote.getAnnualPremium()),
        () -> assertNull(quote.getVersion()),
        () -> assertEquals(PROPERTY, quote.getProperty()),
        () -> assertEquals(COVERAGE, quote.getCoverage()));
  }

  @Test
  void defaultConstructorUsesSystemClock() {
    Instant before = Instant.now();
    Quote quote = new Quote(PROPERTY, COVERAGE);

    assertFalse(quote.getCreatedAt().isBefore(before));
    assertNotEquals(draft().getId(), quote.getId());
  }

  @Test
  void rejectsNullConstructorArguments() {
    assertAll(
        () -> assertThrows(NullPointerException.class, () -> new Quote(null, COVERAGE, clock)),
        () -> assertThrows(NullPointerException.class, () -> new Quote(PROPERTY, null, clock)),
        () -> assertThrows(NullPointerException.class, () -> new Quote(PROPERTY, COVERAGE, null)));
  }

  @Test
  void generateSetsPremiumsAndMovesToGenerated() {
    Quote quote = generated();

    assertAll(
        () -> assertEquals(QuoteStatus.GENERATED, quote.getStatus()),
        () -> assertEquals(BASE, quote.getBasePremium()),
        () -> assertEquals(MULTIPLIER, quote.getRiskMultiplier()),
        () -> assertEquals(ANNUAL, quote.getAnnualPremium()));
  }

  @Test
  void generateTwiceIsIllegal() {
    Quote quote = generated();

    assertThrows(IllegalStateException.class, () -> quote.generate(BASE, MULTIPLIER, ANNUAL));
  }

  @Test
  void generateAfterExpiryIsIllegal() {
    Quote quote = draft();
    clock.advance(VALIDITY);

    assertThrows(IllegalStateException.class, () -> quote.generate(BASE, MULTIPLIER, ANNUAL));
  }

  @Test
  void generateRejectsNullPremiums() {
    Quote quote = draft();

    assertAll(
        () -> assertThrows(NPE, () -> quote.generate(null, MULTIPLIER, ANNUAL)),
        () -> assertThrows(NPE, () -> quote.generate(BASE, null, ANNUAL)),
        () -> assertThrows(NPE, () -> quote.generate(BASE, MULTIPLIER, null)));
  }

  @ParameterizedTest(name = "base={0}, multiplier={1}, annual={2}")
  @CsvSource({
    "0, 1.045, 1567.50",
    "-1, 1.045, 1567.50",
    "1500.00, 0, 1567.50",
    "1500.00, -0.5, 1567.50",
    "1500.00, 1.045, 0",
    "1500.00, 1.045, -0.01"
  })
  void generateRejectsNonPositivePremiums(String base, String multiplier, String annual) {
    Quote quote = draft();

    BigDecimal basePremium = new BigDecimal(base);
    BigDecimal riskMultiplier = new BigDecimal(multiplier);
    BigDecimal annualPremium = new BigDecimal(annual);

    assertThrows(
        IllegalArgumentException.class,
        () -> quote.generate(basePremium, riskMultiplier, annualPremium));
    assertEquals(QuoteStatus.DRAFT, quote.getStatus());
  }

  @Test
  void monthlyPremiumIsAnnualOverTwelveRoundedHalfUp() {
    // 1567.50 / 12 = 130.625 -> 130.63
    assertEquals(new BigDecimal("130.63"), generated().getMonthlyPremium());
  }

  @Test
  void monthlyPremiumRequiresGeneratedQuote() {
    assertThrows(IllegalStateException.class, () -> draft().getMonthlyPremium());
  }

  @ParameterizedTest
  @CsvSource({"ACCEPT, ACCEPTED", "REJECT, REJECTED"})
  void generatedQuoteCanBeDecided(Decision decision, QuoteStatus expected) {
    Quote quote = generated();

    decision.apply(quote);

    assertEquals(expected, quote.getStatus());
  }

  @ParameterizedTest
  @EnumSource(Decision.class)
  void draftQuoteCannotBeDecided(Decision decision) {
    Quote quote = draft();

    assertThrows(IllegalStateException.class, () -> decision.apply(quote));
    assertEquals(QuoteStatus.DRAFT, quote.getStatus());
  }

  @ParameterizedTest
  @EnumSource(Decision.class)
  void decidedQuoteCannotBeDecidedAgain(Decision decision) {
    Quote quote = generated();
    quote.accept();

    assertThrows(IllegalStateException.class, () -> decision.apply(quote));
    assertEquals(QuoteStatus.ACCEPTED, quote.getStatus());
  }

  @ParameterizedTest
  @EnumSource(Decision.class)
  void expiredQuoteCannotBeDecided(Decision decision) {
    Quote quote = generated();
    clock.advance(VALIDITY);

    assertThrows(IllegalStateException.class, () -> decision.apply(quote));
    assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
    assertEquals(QuoteStatus.GENERATED, quote.getStoredStatus());
  }

  @Test
  void expiryBoundaryIsInclusive() {
    Quote quote = generated();

    clock.set(quote.getExpiresAt().minusNanos(1));
    assertFalse(quote.isExpired());
    assertEquals(QuoteStatus.GENERATED, quote.getStatus());

    clock.set(quote.getExpiresAt());
    assertTrue(quote.isExpired());
    assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
  }

  @Test
  void draftReportsExpiredAfterExpiry() {
    Quote quote = draft();
    clock.advance(VALIDITY);

    assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
  }

  @ParameterizedTest
  @CsvSource({"ACCEPT, ACCEPTED", "REJECT, REJECTED"})
  void decidedQuotesNeverReportExpired(Decision decision, QuoteStatus expected) {
    Quote quote = generated();
    decision.apply(quote);
    clock.advance(VALIDITY.multipliedBy(2));

    assertTrue(quote.isExpired());
    assertEquals(expected, quote.getStatus());
  }

  @Test
  void restoreRebuildsEveryField() {
    UUID id = UUID.randomUUID();
    Instant expiresAt = START.plus(VALIDITY);

    Quote quote =
        Quote.restore(
            id,
            PROPERTY,
            COVERAGE,
            BASE,
            MULTIPLIER,
            ANNUAL,
            QuoteStatus.GENERATED,
            START,
            expiresAt,
            7L,
            clock);

    assertAll(
        () -> assertEquals(id, quote.getId()),
        () -> assertEquals(PROPERTY, quote.getProperty()),
        () -> assertEquals(COVERAGE, quote.getCoverage()),
        () -> assertEquals(BASE, quote.getBasePremium()),
        () -> assertEquals(MULTIPLIER, quote.getRiskMultiplier()),
        () -> assertEquals(ANNUAL, quote.getAnnualPremium()),
        () -> assertEquals(QuoteStatus.GENERATED, quote.getStoredStatus()),
        () -> assertEquals(START, quote.getCreatedAt()),
        () -> assertEquals(expiresAt, quote.getExpiresAt()),
        () -> assertEquals(7L, quote.getVersion()));
  }

  @Test
  void restoredQuoteFollowsLifecycleRules() {
    Quote quote =
        Quote.restore(
            UUID.randomUUID(),
            PROPERTY,
            COVERAGE,
            BASE,
            MULTIPLIER,
            ANNUAL,
            QuoteStatus.GENERATED,
            START,
            START.plus(VALIDITY),
            0L,
            clock);

    quote.accept();

    assertEquals(QuoteStatus.ACCEPTED, quote.getStatus());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"id", "property", "coverage", "status", "createdAt", "expiresAt", "clock"})
  void restoreRejectsMissingRequiredField(String missing) {
    assertThrows(
        NullPointerException.class,
        () ->
            Quote.restore(
                missing.equals("id") ? null : UUID.randomUUID(),
                missing.equals("property") ? null : PROPERTY,
                missing.equals("coverage") ? null : COVERAGE,
                null,
                null,
                null,
                missing.equals("status") ? null : QuoteStatus.DRAFT,
                missing.equals("createdAt") ? null : START,
                missing.equals("expiresAt") ? null : START.plus(VALIDITY),
                0L,
                missing.equals("clock") ? null : clock));
  }

  @net.jqwik.api.Property
  void statusIsExpiredExactlyWhenValidityHasElapsed(
      @ForAll @LongRange(min = 0, max = 60L * 24 * 60 * 60) long elapsedSeconds) {
    MutableClock propertyClock = new MutableClock(START);
    Quote quote = new Quote(PROPERTY, COVERAGE, propertyClock);
    quote.generate(BASE, MULTIPLIER, ANNUAL);

    propertyClock.advance(Duration.ofSeconds(elapsedSeconds));

    boolean expired = elapsedSeconds >= VALIDITY.toSeconds();
    assertEquals(expired, quote.isExpired());
    assertEquals(expired ? QuoteStatus.EXPIRED : QuoteStatus.GENERATED, quote.getStatus());
  }

  enum Decision {
    ACCEPT(Quote::accept),
    REJECT(Quote::reject);

    private final Consumer<Quote> action;

    Decision(Consumer<Quote> action) {
      this.action = action;
    }

    void apply(Quote quote) {
      action.accept(quote);
    }
  }
}
