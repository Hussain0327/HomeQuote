package com.homequote.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.homequote.domain.ConstructionType;
import com.homequote.domain.Coverage;
import com.homequote.domain.Property;
import com.homequote.domain.Quote;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryQuoteRepositoryTest {
  private final QuoteRepository repository = new InMemoryQuoteRepository();
  private final Quote quote = newQuote();

  @Test
  void save_storesAndReturnsQuote() {
    assertSame(quote, repository.save(quote));

    assertSame(quote, repository.findById(quote.getId()).orElseThrow());
    assertTrue(repository.existsById(quote.getId()));
    assertEquals(1, repository.count());
  }

  @Test
  void save_sameQuoteTwiceStoresItOnce() {
    repository.save(quote);
    repository.save(quote);

    assertEquals(1, repository.count());
  }

  @Test
  void unknownId_isNotFound() {
    UUID unknownId = UUID.randomUUID();

    assertEquals(Optional.empty(), repository.findById(unknownId));
    assertFalse(repository.existsById(unknownId));
    assertFalse(repository.deleteById(unknownId));
  }

  @Test
  void findAll_returnsEveryQuote() {
    Quote other = newQuote();
    repository.save(quote);
    repository.save(other);

    List<Quote> all = repository.findAll();

    assertEquals(2, all.size());
    assertEquals(Set.of(quote, other), Set.copyOf(all));
  }

  @Test
  void findAll_returnsUnmodifiableSnapshot() {
    List<Quote> before = repository.findAll();
    repository.save(quote);

    assertTrue(before.isEmpty());
    assertThrows(UnsupportedOperationException.class, () -> before.add(quote));
  }

  @Test
  void deleteById_removesOnlyThatQuote() {
    Quote other = newQuote();
    repository.save(quote);
    repository.save(other);

    assertTrue(repository.deleteById(quote.getId()));

    assertFalse(repository.existsById(quote.getId()));
    assertEquals(List.of(other), repository.findAll());
  }

  @Test
  void operations_rejectNulls() {
    assertThrows(NullPointerException.class, () -> repository.save(null));
    assertThrows(NullPointerException.class, () -> repository.findById(null));
    assertThrows(NullPointerException.class, () -> repository.deleteById(null));
    assertThrows(NullPointerException.class, () -> repository.existsById(null));
  }

  private static Quote newQuote() {
    return new Quote(
        new Property(new BigDecimal("300000"), 2000, 2000, "12345", ConstructionType.BRICK, 5, 0),
        new Coverage(new BigDecimal("300000"), new BigDecimal("1000")));
  }
}
