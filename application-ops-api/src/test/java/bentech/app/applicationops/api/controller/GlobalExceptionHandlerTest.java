// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.domain.enums.CaseType;
import bentech.app.applicationops.core.service.CaseService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Tests the {@link GlobalExceptionHandler} by sending requests with
 * malformed UUIDs and invalid enum values to a real controller
 * ({@link CaseController}), verifying that the global exception handler
 * produces consistent JSON error responses.
 */
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    var testService = new CaseService(null, null, null) {
      @Override
      public Optional<Case> findById(UUID id) {
        return Optional.empty();
      }

      @Override
      public Case createFromOffer(UUID offerId, CaseType type) {
        return new Case().setId(UUID.randomUUID());
      }

      @Override
      public Case assignProvider(UUID id, UUID providerId) {
        return new Case();
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(new CaseController(testService))
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Test
  @DisplayName("malformed UUID in path returns 400 with INVALID_UUID error")
  void malformedUuidInPathReturnsInvalidUuid() throws Exception {
    mockMvc
      .perform(get("/api/v1/cases/not-a-uuid"))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.error").value("INVALID_UUID"))
      .andExpect(jsonPath("$.message").isString());
  }

  @Test
  @DisplayName(
    "malformed UUID in POST body returns 400 with INVALID_UUID error"
  )
  void malformedUuidInBodyReturnsInvalidUuid() throws Exception {
    String body = """
      {
          "projectOfferId": "not-a-uuid",
          "caseType": "APPLICATION"
      }
      """;

    mockMvc
      .perform(
        post("/api/v1/cases")
          .contentType(MediaType.APPLICATION_JSON)
          .content(body)
      )
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.error").value("INVALID_UUID"))
      .andExpect(jsonPath("$.message").isString());
  }

  @Test
  @DisplayName("invalid enum value in body returns 400 with INVALID_UUID error")
  void invalidEnumValueReturnsBadRequest() throws Exception {
    String body = """
      {
          "projectOfferId": "00000000-0000-0000-0000-000000000001",
          "caseType": "NONEXISTENT_TYPE"
      }
      """;

    mockMvc
      .perform(
        post("/api/v1/cases")
          .contentType(MediaType.APPLICATION_JSON)
          .content(body)
      )
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.error").value("INVALID_UUID"))
      .andExpect(jsonPath("$.message").isString());
  }

  @Test
  @DisplayName("malformed UUID in assign-provider body returns 400")
  void malformedUuidInAssignProviderBodyReturns400() throws Exception {
    String body = """
      {
          "providerProfileId": "bad-uuid-value"
      }
      """;

    mockMvc
      .perform(
        post(
          "/api/v1/cases/00000000-0000-0000-0000-000000000001/assign-provider"
        )
          .contentType(MediaType.APPLICATION_JSON)
          .content(body)
      )
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.error").value("INVALID_UUID"));
  }
}
