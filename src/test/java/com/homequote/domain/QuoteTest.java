package com.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuoteTest {
  private static final Property PROPERTY =
      new Property(new BigDecimal("300000"), 2000, 2000, "12345", ConstructionType.BRICK, 5, 0);
  private static final Coverage COVERAGE =
      new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));
  private static final BigDecimal BASE = new BigDecimal("1000.00");
  private static final BigDecimal MULTIPLIER = new BigDecimal("0.95");
  private static final BigDecimal ANNUAL = new BigDecimal("950.00");

  private final Quote quote = new Quote(PROPERTY, COVERAGE);

  @Test
  void constructor_createsDraftExpiringInThirtyDays() {
    assertSame(PROPERTY, quote.getProperty());
    assertSame(COVERAGE, quote.getCoverage());
    assertEquals(QuoteStatus.DRAFT, quote.getStatus());
    assertEquals(quote.getCreatedAt().plusDays(30), quote.getExpiresAt());
    assertFalse(quote.isExpired());
    assertNull(quote.getBasePremium());
    assertNull(quote.getRiskMultiplier());
    assertNull(quote.getAnnualPremium());
  }

  @Test
  void constructor_assignsUniqueIds() {
    assertNotEquals(quote.getId(), new Quote(PROPERTY, COVERAGE).getId());
  }

  @Test
  void constructor_rejectsNulls() {
    assertThrows(NullPointerException.class, () -> new Quote(null, COVERAGE));
    assertThrows(NullPointerException.class, () -> new Quote(PROPERTY, null));
  }

  @Test
  void generate_storesPremiumsAndUpdatesStatus() {
    generate();

    assertEquals(BASE, quote.getBasePremium());
    assertEquals(MULTIPLIER, quote.getRiskMultiplier());
    assertEquals(ANNUAL, quote.getAnnualPremium());
    assertEquals(QuoteStatus.GENERATED, quote.getStatus());
  }

  @Test
  void generate_rejectsNonDraftQuote() {
    generate();

    assertThrows(IllegalStateException.class, this::generate);
  }

  @ParameterizedTest
  @CsvSource({"0, 1, 1", "1, 0, 1", "1, 1, 0", "-1, 1, 1", "1, -1, 1", "1, 1, -1"})
  void generate_rejectsNonPositiveValuesAndStaysDraft(
      BigDecimal base, BigDecimal multiplier, BigDecimal annual) {
    assertThrows(IllegalArgumentException.class, () -> quote.generate(base, multiplier, annual));
    assertEquals(QuoteStatus.DRAFT, quote.getStatus());
  }

  @Test
  void generate_rejectsNulls() {
    assertThrows(NullPointerException.class, () -> quote.generate(null, MULTIPLIER, ANNUAL));
    assertThrows(NullPointerException.class, () -> quote.generate(BASE, null, ANNUAL));
    assertThrows(NullPointerException.class, () -> quote.generate(BASE, MULTIPLIER, null));
  }

  @ParameterizedTest
  @CsvSource({"1200.00, 100.00", "1000.00, 83.33", "950.00, 79.17", "0.06, 0.01"})
  void getMonthlyPremium_dividesByTwelveRoundingHalfUp(BigDecimal annual, BigDecimal expected) {
    quote.generate(BASE, MULTIPLIER, annual);

    assertEquals(expected, quote.getMonthlyPremium());
  }

  @Test
  void getMonthlyPremium_rejectsDraftQuote() {
    assertThrows(IllegalStateException.class, quote::getMonthlyPremium);
  }

  @Test
  void accept_acceptsGeneratedQuoteOnce() {
    generate();
    quote.accept();

    assertEquals(QuoteStatus.ACCEPTED, quote.getStatus());
    assertThrows(IllegalStateException.class, quote::accept);
    assertThrows(IllegalStateException.class, quote::reject);
  }

  @Test
  void reject_rejectsGeneratedQuoteOnce() {
    generate();
    quote.reject();

    assertEquals(QuoteStatus.REJECTED, quote.getStatus());
    assertThrows(IllegalStateException.class, quote::reject);
    assertThrows(IllegalStateException.class, quote::accept);
  }

  @Test
  void acceptAndReject_rejectDraftQuote() {
    assertThrows(IllegalStateException.class, quote::accept);
    assertThrows(IllegalStateException.class, quote::reject);
  }

  @Test
  void expiredDraft_cannotBeGenerated() throws ReflectiveOperationException {
    expire();

    assertTrue(quote.isExpired());
    assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
    assertThrows(IllegalStateException.class, this::generate);
  }

  @Test
  void expiredGeneratedQuote_cannotBeAcceptedOrRejected() throws ReflectiveOperationException {
    generate();
    expire();

    assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
    assertThrows(IllegalStateException.class, quote::accept);
    assertThrows(IllegalStateException.class, quote::reject);
  }

  @Test
  void acceptedQuote_staysAcceptedAfterExpirationTime() throws ReflectiveOperationException {
    generate();
    quote.accept();
    expire();

    assertTrue(quote.isExpired());
    assertEquals(QuoteStatus.ACCEPTED, quote.getStatus());
  }

  @Test
  void rejectedQuote_staysRejectedAfterExpirationTime() throws ReflectiveOperationException {
    generate();
    quote.reject();
    expire();

    assertEquals(QuoteStatus.REJECTED, quote.getStatus());
  }

  private void generate() {
    quote.generate(BASE, MULTIPLIER, ANNUAL);
  }

  // shortcut: reflection, because Quote reads the system clock; use a Clock if Quote ever takes
  // one.
  private void expire() throws ReflectiveOperationException {
    var expiresAt = Quote.class.getDeclaredField("expiresAt");
    expiresAt.setAccessible(true);
    expiresAt.set(quote, LocalDateTime.now().minusSeconds(1));
  }
}
