package com.hussain.homequote.repository;

import com.hussain.homequote.domain.Quote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuoteRepository {

  Quote save(Quote quote);

  Optional<Quote> findById(UUID id);

  List<Quote> findAll();

  boolean deleteById(UUID id);

  boolean existsById(UUID id);

  long count();
}
