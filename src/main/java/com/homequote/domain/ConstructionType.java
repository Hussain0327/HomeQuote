package com.homequote.domain;

/** Primary construction material of an insured property. */
public enum ConstructionType {
  /** Wood-frame construction. */
  WOOD("Wood"),
  /** Brick construction. */
  BRICK("Brick"),
  /** Concrete construction. */
  CONCRETE("Concrete"),
  /** Steel-frame construction. */
  STEEL("Steel"),
  /** Masonry construction other than brick. */
  MASONRY("Masonry");

  private final String displayName;

  ConstructionType(String displayName) {
    this.displayName = displayName;
  }

  /** Returns the human-readable name of this construction type, such as {@code "Wood"}. */
  @Override
  public String toString() {
    return displayName;
  }
}
