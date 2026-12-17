package com.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CoverageTest {
  @ParameterizedTest
  @CsvSource({"300000, 1000", "300000, 0", "10000, 9999.99"})
  void constructor_acceptsValidAmounts(BigDecimal amount, BigDecimal deductible) {
    assertDoesNotThrow(() -> new Coverage(amount, deductible));
  }

  @ParameterizedTest
  @CsvSource({
    "0, 0, Coverage amount must be at least 10000",
    "-1, 0, Coverage amount must be at least 10000",
    "9999.99, 0, Coverage amount must be at least 10000",
    "10000, -0.01, Deductible cannot be negative",
    "10000, 10000, Deductible must be less than coverage amount",
    "10000, 10000.01, Deductible must be less than coverage amount"
  })
  void constructor_rejectsInvalidAmounts(
      BigDecimal amount, BigDecimal deductible, String expectedMessage) {
    var exception =
        assertThrows(IllegalArgumentException.class, () -> new Coverage(amount, deductible));

    assertEquals(expectedMessage, exception.getMessage());
  }

  @Test
  void constructor_rejectsNulls() {
    assertThrows(NullPointerException.class, () -> new Coverage(null, BigDecimal.ONE));
    assertThrows(NullPointerException.class, () -> new Coverage(BigDecimal.ONE, null));
  }
}
