package com.homequote.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.homequote.domain.ConstructionType;
import com.homequote.domain.Coverage;
import com.homequote.domain.Property;
import java.math.BigDecimal;
import java.time.Year;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PremiumCalculatorTest {
  private final PremiumCalculator calculator = new PremiumCalculator();

  @ParameterizedTest
  @CsvSource({"300000, 1500.00", "10001, 50.01", "10000.99, 50.00"})
  void calculateBasePremium_chargesHalfPercentRoundingHalfUp(
      BigDecimal amount, BigDecimal expected) {
    assertEquals(expected, calculator.calculateBasePremium(new Coverage(amount, BigDecimal.ZERO)));
  }

  // Every row includes the construction factor, since each material has one.
  @ParameterizedTest
  @CsvSource({
    // Construction type.
    "10, 5, 0, WOOD, 1000, 1.10",
    "10, 5, 0, BRICK, 1000, 0.95",
    "10, 5, 0, CONCRETE, 1000, 0.90",
    "10, 5, 0, STEEL, 1000, 0.95",
    "10, 5, 0, MASONRY, 1000, 0.95",
    // Property age: 0.95 * 1.25 once over 50 years.
    "50, 5, 0, BRICK, 1000, 0.95",
    "51, 5, 0, BRICK, 1000, 1.1875",
    // Roof age: 0.95 * 1.30 once over 20 years.
    "30, 20, 0, BRICK, 1000, 0.95",
    "30, 21, 0, BRICK, 1000, 1.235",
    // Claims: 0.95 * 1.15 per claim.
    "10, 5, 1, BRICK, 1000, 1.0925",
    "10, 5, 2, BRICK, 1000, 1.256375",
    // Deductible: 0.95 * 1.10 below 1000, 0.95 * 0.90 from 2500.
    "10, 5, 0, BRICK, 999.99, 1.045",
    "10, 5, 0, BRICK, 2499.99, 0.95",
    "10, 5, 0, BRICK, 2500, 0.855",
    // All surcharges: 1.25 * 1.30 * 1.15^2 * 1.10 * 1.10.
    "51, 21, 2, WOOD, 500, 2.600365625"
  })
  void calculateRiskMultiplier_combinesApplicableFactors(
      int age,
      int roofAge,
      int claims,
      ConstructionType type,
      BigDecimal deductible,
      BigDecimal expected) {
    BigDecimal actual =
        calculator.calculateRiskMultiplier(
            property(age, roofAge, claims, type), coverage(deductible));

    // Trailing zeros depend on how many factors were multiplied and carry no meaning.
    assertEquals(expected.stripTrailingZeros(), actual.stripTrailingZeros());
  }

  @ParameterizedTest
  @CsvSource({"10, 5, 0, BRICK, 1000, 1425.00", "51, 21, 2, WOOD, 500, 3900.55"})
  void calculateAnnualPremium_appliesMultiplierAndRoundsToCents(
      int age,
      int roofAge,
      int claims,
      ConstructionType type,
      BigDecimal deductible,
      BigDecimal expected) {
    assertEquals(
        expected,
        calculator.calculateAnnualPremium(
            property(age, roofAge, claims, type), coverage(deductible)));
  }

  @Test
  void calculations_rejectNulls() {
    Property property = property(10, 5, 0, ConstructionType.BRICK);
    Coverage coverage = coverage(new BigDecimal("1000"));

    assertThrows(NullPointerException.class, () -> calculator.calculateBasePremium(null));
    assertThrows(
        NullPointerException.class, () -> calculator.calculateRiskMultiplier(null, coverage));
    assertThrows(
        NullPointerException.class, () -> calculator.calculateRiskMultiplier(property, null));
    assertThrows(
        NullPointerException.class, () -> calculator.calculateAnnualPremium(null, coverage));
    assertThrows(
        NullPointerException.class, () -> calculator.calculateAnnualPremium(property, null));
  }

  private static Property property(int age, int roofAge, int claims, ConstructionType type) {
    return new Property(
        new BigDecimal("300000"),
        Year.now().getValue() - age,
        2000,
        "12345",
        type,
        roofAge,
        claims);
  }

  private static Coverage coverage(BigDecimal deductible) {
    return new Coverage(new BigDecimal("300000"), deductible);
  }
}
