package com.hussain.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuoteStatusTest {

  @ParameterizedTest
  @CsvSource({
    "DRAFT, Draft, false",
    "GENERATED, Generated, false",
    "ACCEPTED, Accepted, true",
    "REJECTED, Rejected, true",
    "EXPIRED, Expired, true"
  })
  void describesEachStatus(QuoteStatus status, String displayName, boolean terminal) {
    assertEquals(displayName, status.getDisplayName());
    assertEquals(displayName, status.toString());
    assertEquals(terminal, status.isTerminal());
  }
}
