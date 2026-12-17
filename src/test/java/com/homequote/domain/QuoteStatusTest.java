package com.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuoteStatusTest {
  @ParameterizedTest
  @CsvSource({
    "DRAFT, Draft",
    "GENERATED, Generated",
    "ACCEPTED, Accepted",
    "EXPIRED, Expired",
    "REJECTED, Rejected"
  })
  void toString_returnsDisplayName(QuoteStatus status, String expected) {
    assertEquals(expected, status.toString());
  }
}
