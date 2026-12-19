package com.hussain.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Year;
import net.jqwik.api.ForAll;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Negative;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PropertyTest {
  private static final BigDecimal PROPERTY_VALUE = new BigDecimal("500000");
  private static final int CURRENT_YEAR = Year.now().getValue();
  private static final int YEAR_BUILT = CURRENT_YEAR - 30;
  private static final int SQUARE_FOOTAGE = 2500;
  private static final String ZIP_CODE = "07069";
  private static final ConstructionType TYPE = ConstructionType.BRICK;
  private static final int ROOF_AGE = 10;
  private static final int PREVIOUS_CLAIMS = 2;

  @Test
  void shouldCreateValidProperty() {
    Property property =
        new Property(
            PROPERTY_VALUE, YEAR_BUILT, SQUARE_FOOTAGE, ZIP_CODE, TYPE, ROOF_AGE, PREVIOUS_CLAIMS);

    assertAll(
        () -> assertEquals(PROPERTY_VALUE, property.propertyValue()),
        () -> assertEquals(YEAR_BUILT, property.yearBuilt()),
        () -> assertEquals(SQUARE_FOOTAGE, property.squareFootage()),
        () -> assertEquals(ZIP_CODE, property.zipCode()),
        () -> assertEquals(TYPE, property.constructionType()),
        () -> assertEquals(ROOF_AGE, property.roofAge()),
        () -> assertEquals(PREVIOUS_CLAIMS, property.previousClaims()),
        () -> assertEquals(30, property.age()));
  }

  @Test
  void shouldRejectNullPropertyValue() {
    assertThrows(
        NullPointerException.class,
        () ->
            new Property(
                null, YEAR_BUILT, SQUARE_FOOTAGE, ZIP_CODE, TYPE, ROOF_AGE, PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-1", "-100", "-999999", "-0.01"})
  void shouldRejectInvalidPropertyValue(String value) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                new BigDecimal(value),
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.01", "1", "100000", "9999999.99"})
  void shouldAcceptPositivePropertyValue(String value) {
    assertDoesNotThrow(
        () ->
            new Property(
                new BigDecimal(value),
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(ints = {-100, -1, 0})
  void shouldRejectInvalidYearBuilt(int yearBuilt) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE, yearBuilt, SQUARE_FOOTAGE, ZIP_CODE, TYPE, 0, PREVIOUS_CLAIMS));
  }

  @Test
  void shouldRejectFutureYearBuilt() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                CURRENT_YEAR + 1,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                TYPE,
                0,
                PREVIOUS_CLAIMS));
  }

  @Test
  void shouldAcceptCurrentYearBuilt() {
    Property property =
        new Property(
            PROPERTY_VALUE, CURRENT_YEAR, SQUARE_FOOTAGE, ZIP_CODE, TYPE, 0, PREVIOUS_CLAIMS);

    assertEquals(0, property.age());
  }

  @ParameterizedTest
  @ValueSource(ints = {-1000, -1, 0})
  void shouldRejectInvalidSquareFootage(int squareFootage) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                squareFootage,
                ZIP_CODE,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @NullSource
  void shouldRejectNullZipCode(String zipCode) {
    assertThrows(
        NullPointerException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                zipCode,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "1234", "123456", "ABCDE", "12A45", "12 45", "12345-6789"})
  void shouldRejectInvalidZipCode(String zipCode) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                zipCode,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(strings = {"00000", "07069", "10001", "90210", "99999"})
  void shouldAcceptFiveDigitZipCode(String zipCode) {
    assertDoesNotThrow(
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                zipCode,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @Test
  void shouldRejectNullConstructionType() {
    assertThrows(
        NullPointerException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                null,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(ints = {-100, -1})
  void shouldRejectNegativeRoofAge(int roofAge) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                TYPE,
                roofAge,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @CsvSource({"10, 11", "20, 25", "30, 31", "0, 1", "50, 100"})
  void shouldRejectRoofOlderThanProperty(int propertyAge, int roofAge) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                CURRENT_YEAR - propertyAge,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                TYPE,
                roofAge,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @CsvSource({"0, 0", "10, 0", "10, 10", "30, 15", "50, 50"})
  void shouldAcceptValidRoofAge(int propertyAge, int roofAge) {
    assertDoesNotThrow(
        () ->
            new Property(
                PROPERTY_VALUE,
                CURRENT_YEAR - propertyAge,
                SQUARE_FOOTAGE,
                ZIP_CODE,
                TYPE,
                roofAge,
                PREVIOUS_CLAIMS));
  }

  @ParameterizedTest
  @ValueSource(ints = {101, 150, 1000, Integer.MAX_VALUE})
  void shouldRejectExcessivePreviousClaims(int claims) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE, YEAR_BUILT, SQUARE_FOOTAGE, ZIP_CODE, TYPE, ROOF_AGE, claims));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 50, 99, 100})
  void shouldAcceptValidPreviousClaims(int claims) {
    assertDoesNotThrow(
        () ->
            new Property(
                PROPERTY_VALUE, YEAR_BUILT, SQUARE_FOOTAGE, ZIP_CODE, TYPE, ROOF_AGE, claims));
  }

  @net.jqwik.api.Property(tries = 1000)
  void shouldRejectNegativeClaims(@ForAll @Negative int claims) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE, YEAR_BUILT, SQUARE_FOOTAGE, ZIP_CODE, TYPE, ROOF_AGE, claims));
  }

  @net.jqwik.api.Property(tries = 1000)
  void shouldRejectNegativeSquareFootage(@ForAll @Negative int squareFootage) {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Property(
                PROPERTY_VALUE,
                YEAR_BUILT,
                squareFootage,
                ZIP_CODE,
                TYPE,
                ROOF_AGE,
                PREVIOUS_CLAIMS));
  }

  @net.jqwik.api.Property(tries = 1000)
  void shouldCalculatePropertyAgeCorrectly(@ForAll @IntRange(min = 1, max = 2000) int yearBuilt) {

    Property property =
        new Property(PROPERTY_VALUE, yearBuilt, SQUARE_FOOTAGE, ZIP_CODE, TYPE, 0, PREVIOUS_CLAIMS);

    assertEquals(CURRENT_YEAR - yearBuilt, property.age());
  }

  @net.jqwik.api.Property(tries = 1000)
  void shouldAcceptValidPropertyCombinations(
      @ForAll @IntRange(min = 1, max = 10000000) int value,
      @ForAll @IntRange(min = 1, max = 100000) int squareFootage,
      @ForAll @IntRange(min = 0, max = 30) int roofAge,
      @ForAll @IntRange(min = 0, max = 100) int claims,
      @ForAll ConstructionType type) {

    Property property =
        new Property(
            BigDecimal.valueOf(value), YEAR_BUILT, squareFootage, ZIP_CODE, type, roofAge, claims);

    assertAll(
        () -> assertEquals(BigDecimal.valueOf(value), property.propertyValue()),
        () -> assertEquals(squareFootage, property.squareFootage()),
        () -> assertEquals(roofAge, property.roofAge()),
        () -> assertEquals(claims, property.previousClaims()),
        () -> assertEquals(type, property.constructionType()));
  }
}
