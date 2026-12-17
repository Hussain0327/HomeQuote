package com.homequote.repository;

import com.homequote.domain.Quote;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A {@link QuoteRepository} that keeps quotes in memory, so they are lost when the application
 * stops.
 *
 * <p>Repository operations are thread-safe, but the stored {@link Quote} objects are mutable and
 * shared with callers, not copied.
 */
public class InMemoryQuoteRepository implements QuoteRepository {
  private final Map<UUID, Quote> quotes = new ConcurrentHashMap<>();

  @Override
  public Quote save(Quote quote) {
    Objects.requireNonNull(quote, "Quote is required");

    quotes.put(quote.getId(), quote);

    return quote;
  }

  @Override
  public Optional<Quote> findById(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return Optional.ofNullable(quotes.get(id));
  }

  @Override
  public List<Quote> findAll() {
    return List.copyOf(quotes.values());
  }

  @Override
  public boolean deleteById(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return quotes.remove(id) != null;
  }

  @Override
  public boolean existsById(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return quotes.containsKey(id);
  }

  @Override
  public long count() {
    return quotes.size();
  }
}
