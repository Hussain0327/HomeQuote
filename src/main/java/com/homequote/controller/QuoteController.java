package com.homequote.controller;

import com.homequote.domain.Quote;
import com.homequote.dto.QuoteRequest;
import com.homequote.dto.QuoteResponse;
import com.homequote.service.QuoteService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * HTTP endpoints for creating and managing home insurance quotes under {@code /api/quotes}.
 *
 * <p>Errors are reported by {@link com.homequote.exception.GlobalExceptionHandler}.
 */
@RestController
@RequestMapping("/api/quotes")
public class QuoteController {
  private final QuoteService quoteService;

  /**
   * Creates a controller that delegates to the given service.
   *
   * @param quoteService the service that manages quotes
   */
  public QuoteController(QuoteService quoteService) {
    this.quoteService = quoteService;
  }

  /**
   * Prices and stores a new quote.
   *
   * @param request the property and coverage to quote
   * @return 201 Created with the generated quote and its URL in the {@code Location} header
   */
  @PostMapping
  public ResponseEntity<QuoteResponse> createQuote(@Valid @RequestBody QuoteRequest request) {
    Quote quote = quoteService.createQuote(request.toProperty(), request.toCoverage());
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(quote.getId())
            .toUri();

    return ResponseEntity.created(location).body(QuoteResponse.from(quote));
  }

  /**
   * Returns every stored quote, in no particular order.
   *
   * @return the stored quotes
   */
  @GetMapping
  public List<QuoteResponse> getAllQuotes() {
    return quoteService.getAllQuotes().stream().map(QuoteResponse::from).toList();
  }

  /**
   * Returns a single quote.
   *
   * @param id the quote ID
   * @return the quote
   */
  @GetMapping("/{id}")
  public QuoteResponse getQuote(@PathVariable UUID id) {
    return QuoteResponse.from(quoteService.getQuote(id));
  }

  /**
   * Accepts a generated quote.
   *
   * @param id the quote ID
   * @return the accepted quote
   */
  @PostMapping("/{id}/accept")
  public QuoteResponse acceptQuote(@PathVariable UUID id) {
    return QuoteResponse.from(quoteService.acceptQuote(id));
  }

  /**
   * Rejects a generated quote.
   *
   * @param id the quote ID
   * @return the rejected quote
   */
  @PostMapping("/{id}/reject")
  public QuoteResponse rejectQuote(@PathVariable UUID id) {
    return QuoteResponse.from(quoteService.rejectQuote(id));
  }

  /**
   * Deletes a quote, responding with 204 No Content.
   *
   * @param id the quote ID
   */
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteQuote(@PathVariable UUID id) {
    quoteService.deleteQuote(id);
  }
}
