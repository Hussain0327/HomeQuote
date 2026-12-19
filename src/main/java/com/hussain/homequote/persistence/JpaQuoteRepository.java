package com.hussain.homequote.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaQuoteRepository extends JpaRepository<QuoteEntity, UUID> {}
