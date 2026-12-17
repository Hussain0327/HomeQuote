package com.homequote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Year;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class QuoteControllerTest {
  private static final String VALID_REQUEST =
      """
      {
        "propertyValue": 300000,
        "yearBuilt": %d,
        "squareFootage": 2000,
        "zipCode": "12345",
        "constructionType": "BRICK",
        "roofAge": 5,
        "previousClaims": 0,
        "coverageAmount": 300000,
        "deductible": 1000
      }
      """
          .formatted(Year.now().getValue() - 10);

  @Autowired private MockMvc mockMvc;

  @Test
  void createQuote_returnsCreatedPricedQuote() throws Exception {
    MvcResult result =
        createQuote(VALID_REQUEST)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("GENERATED"))
            .andExpect(jsonPath("$.basePremium").value(1500.00))
            .andExpect(jsonPath("$.riskMultiplier").value(0.95))
            .andExpect(jsonPath("$.annualPremium").value(1425.00))
            .andExpect(jsonPath("$.monthlyPremium").value(118.75))
            .andReturn();
    String id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");

    assertThat(result.getResponse().getHeader("Location")).endsWith("/api/quotes/" + id);
  }

  @Test
  void createQuote_reportsMissingFields() throws Exception {
    createQuote("{\"zipCode\": \"12345\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.coverageAmount").value("must not be null"))
        .andExpect(jsonPath("$.errors.previousClaims").value("must not be null"))
        .andExpect(jsonPath("$.errors.zipCode").doesNotExist());
  }

  @Test
  void createQuote_reportsDomainValidationFailure() throws Exception {
    createQuote(VALID_REQUEST.replace("\"12345\"", "\"1234\""))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Invalid ZIP code"));
  }

  @Test
  void createQuote_rejectsUnknownConstructionType() throws Exception {
    createQuote(VALID_REQUEST.replace("BRICK", "GLASS")).andExpect(status().isBadRequest());
  }

  @Test
  void getQuote_returnsStoredQuote() throws Exception {
    String id = idOf(VALID_REQUEST);

    mockMvc
        .perform(get("/api/quotes/{id}", id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id));
  }

  @Test
  void getQuote_returnsNotFoundForUnknownId() throws Exception {
    UUID id = UUID.randomUUID();

    mockMvc
        .perform(get("/api/quotes/{id}", id))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.detail").value("Quote not found with ID: " + id));
  }

  @Test
  void getQuote_rejectsMalformedId() throws Exception {
    mockMvc.perform(get("/api/quotes/not-a-uuid")).andExpect(status().isBadRequest());
  }

  @Test
  void getAllQuotes_includesCreatedQuote() throws Exception {
    String id = idOf(VALID_REQUEST);

    mockMvc
        .perform(get("/api/quotes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].id", hasItem(id)));
  }

  @Test
  void acceptQuote_acceptsOnceThenConflicts() throws Exception {
    String id = idOf(VALID_REQUEST);

    mockMvc
        .perform(post("/api/quotes/{id}/accept", id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACCEPTED"));
    mockMvc
        .perform(post("/api/quotes/{id}/accept", id))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("Quote must be generated"));
  }

  @Test
  void rejectQuote_rejectsGeneratedQuote() throws Exception {
    mockMvc
        .perform(post("/api/quotes/{id}/reject", idOf(VALID_REQUEST)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"));
  }

  @Test
  void deleteQuote_removesQuote() throws Exception {
    String id = idOf(VALID_REQUEST);

    mockMvc.perform(delete("/api/quotes/{id}", id)).andExpect(status().isNoContent());
    mockMvc.perform(get("/api/quotes/{id}", id)).andExpect(status().isNotFound());
    mockMvc.perform(delete("/api/quotes/{id}", id)).andExpect(status().isNotFound());
  }

  private ResultActions createQuote(String json) throws Exception {
    return mockMvc.perform(
        post("/api/quotes").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private String idOf(String json) throws Exception {
    String body =
        createQuote(json)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

    return JsonPath.read(body, "$.id");
  }
}
