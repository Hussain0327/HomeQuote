package com.hussain.homequote.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hussain.homequote.domain.ConstructionType;
import com.hussain.homequote.domain.Coverage;
import com.hussain.homequote.domain.Property;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import net.jqwik.api.ForAll;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PremiumCalculatorTest {

  private static final int CURRENT_YEAR = Year.now().getValue();

  private final PremiumCalculator calculator = new PremiumCalculator();

  private static Property property(int age, int roofAge, ConstructionType type, int claims) {
    return new Property(
        new BigDecimal("400000"), CURRENT_YEAR - age, 2000, "10001", type, roofAge, claims);
  }

  private static Coverage coverageWithDeductible(String deductible) {
    return new Coverage(new BigDecimal("300000"), new BigDecimal(deductible));
  }

  private static void assertSameValue(String expected, BigDecimal actual) {
    assertEquals(
        0, new BigDecimal(expected).compareTo(actual), () -> expected + " != " + actual);
  }

  @ParameterizedTest(name = "coverage {0} -> base {1}")
  @CsvSource({
    "300000, 1500.00",
    "123456.78, 617.28", // 617.2839 rounds down
    "101, 0.51", // 0.505 rounds half up
    "100.90, 0.50", // 0.5045 rounds down
    "1, 0.01" // 0.005 rounds half up
  })
  void basePremiumIsHalfPercentOfCoverageRoundedToCents(String coverage, String expected) {
    BigDecimal base =
        calculator.calculateBasePremium(new Coverage(new BigDecimal(coverage), BigDecimal.ZERO));

    assertEquals(new BigDecimal(expected), base);
  }

  @ParameterizedTest(name = "age={0} roof={1} {2} claims={3} deductible={4} -> {5}")
  @CsvSource({
    // Construction type alone (neutral age, roof, claims and deductible).
    "10, 5, WOOD, 0, 1500, 1.10",
    "10, 5, BRICK, 0, 1500, 0.95",
    "10, 5, CONCRETE, 0, 1500, 0.90",
    "10, 5, STEEL, 0, 1500, 0.95",
    "10, 5, MASONRY, 0, 1500, 0.95",
    // Property age boundary at 50 years.
    "49, 5, BRICK, 0, 1500, 0.95",
    "50, 5, BRICK, 0, 1500, 1.1875",
    // Roof age boundary at 20 years.
    "30, 19, BRICK, 0, 1500, 0.95",
    "30, 20, BRICK, 0, 1500, 1.235",
    // Claims compound at 1.15 each.
    "10, 5, BRICK, 1, 1500, 1.0925",
    "10, 5, BRICK, 2, 1500, 1.256375",
    // Deductible boundaries: <= 1000 surcharged, >= 2500 discounted.
    "10, 5, BRICK, 0, 1000, 1.045",
    "10, 5, BRICK, 0, 1000.01, 0.95",
    "10, 5, BRICK, 0, 2499.99, 0.95",
    "10, 5, BRICK, 0, 2500, 0.855",
    // Every surcharge at once: 1.25 * 1.30 * 1.10 * 1.15 * 1.10.
    "60, 25, WOOD, 1, 500, 2.2611875"
  })
  void riskMultiplierCombinesEveryFactor(
      int age,
      int roofAge,
      ConstructionType type,
      int claims,
      String deductible,
      String expected) {
    BigDecimal multiplier =
        calculator.totalRiskMultiplier(
            property(age, roofAge, type, claims), coverageWithDeductible(deductible));

    assertSameValue(expected, multiplier);
  }

  @ParameterizedTest(name = "{0} x {1} -> {2}")
  @CsvSource({"1500.00, 1.045, 1567.50", "33.33, 1.005, 33.50", "100.00, 1.00449, 100.45"})
  void annualPremiumIsRoundedHalfUpToCents(String base, String multiplier, String expected) {
    assertEquals(
        new BigDecimal(expected),
        calculator.annualPremium(new BigDecimal(base), new BigDecimal(multiplier)));
  }

  @ParameterizedTest(name = "base={0}, multiplier={1}")
  @CsvSource({"0, 1", "-1, 1", "1, 0", "1, -0.5"})
  void annualPremiumRejectsNonPositiveInputs(String base, String multiplier) {
    BigDecimal basePremium = new BigDecimal(base);
    BigDecimal riskMultiplier = new BigDecimal(multiplier);

    assertThrows(
        IllegalArgumentException.class,
        () -> calculator.annualPremium(basePremium, riskMultiplier));
  }

  @Test
  void rejectsNullInputs() {
    Property property = property(10, 5, ConstructionType.BRICK, 0);
    Coverage coverage = coverageWithDeductible("1500");

    assertThrows(NullPointerException.class, () -> calculator.calculateBasePremium(null));
    assertThrows(NullPointerException.class, () -> calculator.totalRiskMultiplier(null, coverage));
    assertThrows(NullPointerException.class, () -> calculator.totalRiskMultiplier(property, null));
    assertThrows(NullPointerException.class, () -> calculator.annualPremium(null, BigDecimal.ONE));
    assertThrows(NullPointerException.class, () -> calculator.annualPremium(BigDecimal.ONE, null));
  }

  @net.jqwik.api.Property
  void pricingIsPositiveAndConsistentForAnyValidInput(
      @ForAll @IntRange(min = 0, max = 150) int age,
      @ForAll @IntRange(min = 0, max = 150) int roofSeed,
      @ForAll ConstructionType type,
      @ForAll @IntRange(min = 0, max = 100) int claims,
      @ForAll @LongRange(min = 100, max = 100_000_000_000L) long coverageCents,
      @ForAll @IntRange(min = 0, max = 99) int deductiblePercent) {
    Property property = property(age, roofSeed % (age + 1), type, claims);
    BigDecimal coverageAmount = BigDecimal.valueOf(coverageCents, 2);
    BigDecimal deductible =
        coverageAmount
            .multiply(BigDecimal.valueOf(deductiblePercent, 2))
            .setScale(2, RoundingMode.DOWN);
    Coverage coverage = new Coverage(coverageAmount, deductible);

    BigDecimal base = calculator.calculateBasePremium(coverage);
    BigDecimal multiplier = calculator.totalRiskMultiplier(property, coverage);
    BigDecimal annual = calculator.annualPremium(base, multiplier);

    assertTrue(base.signum() > 0);
    assertTrue(multiplier.signum() > 0);
    assertEquals(2, annual.scale());
    assertEquals(base.multiply(multiplier).setScale(2, RoundingMode.HALF_UP), annual);
  }
}
