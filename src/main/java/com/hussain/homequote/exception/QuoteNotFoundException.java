package com.hussain.homequote.exception;

import java.util.UUID;

/** Thrown when no quote exists for a requested ID. */
public class QuoteNotFoundException extends RuntimeException {

  private final UUID quoteId;

  public QuoteNotFoundException(UUID quoteId) {
    super("Quote not found: " + quoteId);
    this.quoteId = quoteId;
  }

  /** Returns the ID that was not found. */
  public UUID getQuoteId() {
    return quoteId;
  }
}
