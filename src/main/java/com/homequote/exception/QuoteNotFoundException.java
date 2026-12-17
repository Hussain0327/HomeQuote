package com.homequote.exception;

import java.util.UUID;

/** Thrown when no quote is stored under a requested ID. */
public class QuoteNotFoundException extends RuntimeException {
  /**
   * Creates an exception whose message names the missing quote.
   *
   * @param id the ID that was not found
   */
  public QuoteNotFoundException(UUID id) {
    super("Quote not found with ID: " + id);
  }
}
