package com.hussain.homequote.domain;

public enum QuoteStatus {
  DRAFT("Draft"),
  GENERATED("Generated"),
  ACCEPTED("Accepted"),
  REJECTED("Rejected"),
  EXPIRED("Expired");

  private final String displayName;

  QuoteStatus(String displayName) {
    this.displayName = displayName;
  }

  public String getDisplayName() {
    return displayName;
  }

  public boolean isTerminal() {
    return switch (this) {
      case ACCEPTED, REJECTED, EXPIRED -> true;
      case DRAFT, GENERATED -> false;
    };
  }

  @Override
  public String toString() {
    return displayName;
  }
}
