package com.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Year;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PropertyTest {
  private static final BigDecimal VALUE = new BigDecimal("300000");

  @Test
  void age_returnsYearsSinceBuilt() {
    assertEquals(10, property("300000", 10, 2000, "12345", 5, 0).age());
  }

  @Test
  void constructor_acceptsBoundaryValues() {
    assertDoesNotThrow(() -> property("0.01", 0, 1, "00000", 0, 0));
    assertDoesNotThrow(() -> property("300000", 10, 2000, "12345", 10, 0));
  }

  @ParameterizedTest
  @CsvSource({
    "0, 10, 2000, 5, 0, Property value must be positive",
    "-1, 10, 2000, 5, 0, Property value must be positive",
    "300000, -1, 2000, 0, 0, Invalid year built",
    "300000, 10, 0, 5, 0, Invalid square footage",
    "300000, 10, 2000, -1, 0, Invalid roof age",
    "300000, 10, 2000, 11, 0, Invalid roof age",
    "300000, 10, 2000, 5, -1, Invalid previous claims"
  })
  void constructor_rejectsOutOfRangeValues(
      String value, int age, int squareFootage, int roofAge, int claims, String expectedMessage) {
    var exception =
        assertThrows(
            IllegalArgumentException.class,
            () -> property(value, age, squareFootage, "12345", roofAge, claims));

    assertEquals(expectedMessage, exception.getMessage());
  }

  @Test
  void constructor_rejectsYearZero() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new Property(VALUE, 0, 2000, "12345", ConstructionType.BRICK, 5, 0));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "1234", "123456", "1234a", "12345-6789"})
  void constructor_rejectsInvalidZipCode(String zipCode) {
    var exception =
        assertThrows(
            IllegalArgumentException.class, () -> property("300000", 10, 2000, zipCode, 5, 0));

    assertEquals("Invalid ZIP code", exception.getMessage());
  }

  @Test
  void constructor_rejectsNulls() {
    assertThrows(
        NullPointerException.class,
        () -> new Property(null, 2000, 2000, "12345", ConstructionType.BRICK, 5, 0));
    assertThrows(
        NullPointerException.class,
        () -> new Property(VALUE, 2000, 2000, null, ConstructionType.BRICK, 5, 0));
    assertThrows(
        NullPointerException.class, () -> new Property(VALUE, 2000, 2000, "12345", null, 5, 0));
  }

  private static Property property(
      String value, int age, int squareFootage, String zipCode, int roofAge, int claims) {
    return new Property(
        new BigDecimal(value),
        Year.now().getValue() - age,
        squareFootage,
        zipCode,
        ConstructionType.BRICK,
        roofAge,
        claims);
  }
}
