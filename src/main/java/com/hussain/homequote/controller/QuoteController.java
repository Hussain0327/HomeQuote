package com.hussain.homequote.controller;

import com.hussain.homequote.domain.Quote;
import com.hussain.homequote.dto.QuoteRequest;
import com.hussain.homequote.dto.QuoteResponse;
import com.hussain.homequote.service.QuoteService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/quotes")
public class QuoteController {
  private final QuoteService quoteService;

  public QuoteController(QuoteService quoteService) {
    this.quoteService = Objects.requireNonNull(quoteService);
  }

  @PostMapping
  public ResponseEntity<QuoteResponse> createQuote(@Valid @RequestBody QuoteRequest request) {
    Quote quote = quoteService.createQuote(request.toProperty(), request.toCoverage());

    URI location = URI.create("/api/quotes/" + quote.getId());

    return ResponseEntity.created(location).body(QuoteResponse.from(quote));
  }

  @GetMapping("/{id}")
  public ResponseEntity<QuoteResponse> getQuote(@PathVariable UUID id) {
    Quote quote = quoteService.getQuote(id);

    return ResponseEntity.ok(QuoteResponse.from(quote));
  }

  @GetMapping
  public ResponseEntity<List<QuoteResponse>> listQuotes() {
    List<QuoteResponse> quotes =
        quoteService.listQuotes().stream().map(QuoteResponse::from).toList();

    return ResponseEntity.ok(quotes);
  }

  @PostMapping("/{id}/accept")
  public ResponseEntity<QuoteResponse> acceptQuote(@PathVariable UUID id) {
    Quote quote = quoteService.acceptQuote(id);

    return ResponseEntity.ok(QuoteResponse.from(quote));
  }

  @PostMapping("/{id}/reject")
  public ResponseEntity<QuoteResponse> rejectQuote(@PathVariable UUID id) {
    Quote quote = quoteService.rejectQuote(id);

    return ResponseEntity.ok(QuoteResponse.from(quote));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteQuote(@PathVariable UUID id) {
    quoteService.deleteQuote(id);

    return ResponseEntity.noContent().build();
  }
}
