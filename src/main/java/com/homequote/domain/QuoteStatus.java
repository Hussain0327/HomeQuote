package com.homequote.domain;

/** Lifecycle state of a {@link Quote}. */
public enum QuoteStatus {
  /** Created, but premiums have not been set yet. */
  DRAFT("Draft"),
  /** Premiums have been set and the quote awaits a decision. */
  GENERATED("Generated"),
  /** Accepted by the customer. This state is final. */
  ACCEPTED("Accepted"),
  /** Passed its expiration time before being accepted or rejected. */
  EXPIRED("Expired"),
  /** Rejected by the customer. This state is final. */
  REJECTED("Rejected");

  private final String displayName;

  QuoteStatus(String displayName) {
    this.displayName = displayName;
  }

  /** Returns the human-readable name of this status, such as {@code "Draft"}. */
  @Override
  public String toString() {
    return displayName;
  }
}
