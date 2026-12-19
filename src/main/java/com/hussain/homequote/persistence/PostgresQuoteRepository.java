package com.hussain.homequote.persistence;

import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.repository.QuoteRepository;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Primary
@Repository
@Transactional(readOnly = true)
public class PostgresQuoteRepository implements QuoteRepository {

  private final JpaQuoteRepository repository;
  private final Clock clock;

  public PostgresQuoteRepository(JpaQuoteRepository repository, Clock clock) {
    this.repository = Objects.requireNonNull(repository);
    this.clock = Objects.requireNonNull(clock);
  }

  @Override
  @Transactional
  public Quote save(Quote quote) {
    Objects.requireNonNull(quote, "Quote is required");

    QuoteEntity entity = QuoteMapper.toEntity(quote);
    return QuoteMapper.toDomain(repository.saveAndFlush(entity), clock);
  }

  @Override
  public Optional<Quote> findById(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return repository.findById(id).map(entity -> QuoteMapper.toDomain(entity, clock));
  }

  @Override
  public List<Quote> findAll() {
    return repository.findAll().stream()
        .map(entity -> QuoteMapper.toDomain(entity, clock))
        .toList();
  }

  @Override
  @Transactional
  public boolean deleteById(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return repository
        .findById(id)
        .map(
            entity -> {
              repository.delete(entity);
              return true;
            })
        .orElse(false);
  }

  @Override
  public boolean existsById(UUID id) {
    Objects.requireNonNull(id, "Quote ID is required");

    return repository.existsById(id);
  }

  @Override
  public long count() {
    return repository.count();
  }
}
