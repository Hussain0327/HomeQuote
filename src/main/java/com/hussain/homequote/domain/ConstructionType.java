package com.hussain.homequote.domain;

public enum ConstructionType {
  WOOD("Wood"),
  BRICK("Brick"),
  CONCRETE("Concrete"),
  STEEL("Steel"),
  MASONRY("Masonry");

  private final String displayName;

  ConstructionType(String displayName) {
    this.displayName = displayName;
  }

  public String getDisplayName() {
    return displayName;
  }

  @Override
  public String toString() {
    return displayName;
  }
}
