package com.hussain.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import net.jqwik.api.ForAll;
import net.jqwik.api.constraints.LongRange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CoverageTest {

  @Test
  void shouldCreateValidCoverage() {
    Coverage coverage = new Coverage(new BigDecimal("300000"), new BigDecimal("1000"));

    assertEquals(new BigDecimal("300000"), coverage.coverageAmount());
    assertEquals(new BigDecimal("1000"), coverage.deductible());
  }

  @Test
  void shouldRejectNullCoverageAmount() {
    assertThrows(NullPointerException.class, () -> new Coverage(null, BigDecimal.ONE));
  }

  @Test
  void shouldRejectNullDeductible() {
    assertThrows(NullPointerException.class, () -> new Coverage(BigDecimal.TEN, null));
  }

  @ParameterizedTest(name = "coverage={0}, deductible={1}")
  @CsvSource({
    "0, 0", // coverage must be positive
    "-1, 0",
    "-0.01, 0",
    "1000, -0.01", // deductible cannot be negative
    "1000, 1000", // deductible must be strictly below coverage
    "1000, 1000.01",
    "0.01, 0.01"
  })
  void shouldRejectInvalidAmounts(String coverageAmount, String deductible) {
    assertThrows(
        IllegalArgumentException.class,
        () -> new Coverage(new BigDecimal(coverageAmount), new BigDecimal(deductible)));
  }

  @ParameterizedTest(name = "coverage={0}, deductible={1}")
  @CsvSource({"0.01, 0", "1000, 0", "1000, 999.99", "250000, 2500", "9999999999999.99, 1"})
  void shouldAcceptBoundaryAmounts(String coverageAmount, String deductible) {
    assertDoesNotThrow(
        () -> new Coverage(new BigDecimal(coverageAmount), new BigDecimal(deductible)));
  }

  @net.jqwik.api.Property
  void anyDeductibleBelowCoverageIsAccepted(
      @ForAll @LongRange(min = 1, max = 1_000_000_000L) long coverageCents,
      @ForAll @LongRange(min = 0, max = 999_999_999L) long deductibleCents) {
    BigDecimal coverage = BigDecimal.valueOf(coverageCents, 2);
    BigDecimal deductible = BigDecimal.valueOf(deductibleCents, 2);

    if (deductible.compareTo(coverage) < 0) {
      assertDoesNotThrow(() -> new Coverage(coverage, deductible));
    } else {
      assertThrows(IllegalArgumentException.class, () -> new Coverage(coverage, deductible));
    }
  }
}
