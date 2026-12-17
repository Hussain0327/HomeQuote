package com.homequote.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConstructionTypeTest {
  @ParameterizedTest
  @CsvSource({
    "WOOD, Wood",
    "BRICK, Brick",
    "CONCRETE, Concrete",
    "STEEL, Steel",
    "MASONRY, Masonry"
  })
  void toString_returnsDisplayName(ConstructionType type, String expected) {
    assertEquals(expected, type.toString());
  }
}
