package com.homequote.repository;

import com.homequote.domain.Quote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Stores {@link Quote} objects by their ID. */
public interface QuoteRepository {
  /**
   * Saves a quote, replacing any stored quote with the same ID.
   *
   * @param quote the quote to save
   * @return the saved quote
   * @throws NullPointerException if {@code quote} is null
   */
  Quote save(Quote quote);

  /**
   * Finds a quote by its ID.
   *
   * @param id the quote ID
   * @return the matching quote, or empty if none is stored
   * @throws NullPointerException if {@code id} is null
   */
  Optional<Quote> findById(UUID id);

  /** Returns an unmodifiable snapshot of all stored quotes, in no particular order. */
  List<Quote> findAll();

  /**
   * Deletes a quote by its ID.
   *
   * @param id the quote ID
   * @return true if a quote was deleted, or false if none was stored under the ID
   * @throws NullPointerException if {@code id} is null
   */
  boolean deleteById(UUID id);

  /**
   * Returns whether a quote is stored under the given ID.
   *
   * @param id the quote ID
   * @throws NullPointerException if {@code id} is null
   */
  boolean existsById(UUID id);

  /** Returns the number of stored quotes. */
  long count();
}
