package com.homequote;

import com.homequote.engine.PremiumCalculator;
import com.homequote.repository.InMemoryQuoteRepository;
import com.homequote.repository.QuoteRepository;
import com.homequote.service.QuoteService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Entry point of the home insurance quoting REST API.
 *
 * <p>The application's components are declared here as beans, so the domain, pricing, repository
 * and service classes need no Spring annotations.
 */
@SpringBootApplication
public class HomeQuoteApplication {
  /**
   * Starts the application.
   *
   * @param args command-line arguments, passed on to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(HomeQuoteApplication.class, args);
  }

  /** Provides the calculator that prices quotes. */
  @Bean
  PremiumCalculator premiumCalculator() {
    return new PremiumCalculator();
  }

  /** Provides the quote store, which is in memory and so is emptied on every restart. */
  @Bean
  QuoteRepository quoteRepository() {
    return new InMemoryQuoteRepository();
  }

  /** Provides the service that the HTTP layer uses to manage quotes. */
  @Bean
  QuoteService quoteService(QuoteRepository quoteRepository, PremiumCalculator premiumCalculator) {
    return new QuoteService(quoteRepository, premiumCalculator);
  }
}
