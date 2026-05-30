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
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("CaseController")
class CaseControllerTest {

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  // Test doubles — stubs that replace the real service
  private Case createdCase;
  private Case foundCase;
  private Case updatedCase;

  private static final UUID OFFER_ID = UUID.randomUUID();
  private static final UUID CASE_ID = UUID.randomUUID();
  private static final UUID PROVIDER_ID = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    createdCase = new Case()
      .setId(CASE_ID)
      .setProjectOfferId(OFFER_ID)
      .setCaseType(CaseType.APPLICATION)
      .setStatus(CaseStatus.NEW);

    // Test double service that returns pre-configured cases
    var testService = new CaseService(null, null, null) {
      @Override
      public Case createFromOffer(UUID offerId, CaseType type) {
        return createdCase;
      }

      @Override
      public Optional<Case> findById(UUID id) {
        return id.equals(CASE_ID)
          ? Optional.of(foundCase != null ? foundCase : createdCase)
          : Optional.empty();
      }

      @Override
      public Case startMatching(UUID id) {
        return updatedCase != null ? updatedCase : createdCase;
      }

      @Override
      public Case assignProvider(UUID id, UUID providerId) {
        return updatedCase != null ? updatedCase : createdCase;
      }

      @Override
      public Case submitForReview(UUID id) {
        return updatedCase != null ? updatedCase : createdCase;
      }

      @Override
      public Case approve(UUID id) {
        return updatedCase != null ? updatedCase : createdCase;
      }

      @Override
      public Case submit(UUID id) {
        return updatedCase != null ? updatedCase : createdCase;
      }

      @Override
      public Case markWon(UUID id) {
        return updatedCase != null ? updatedCase : createdCase;
      }

      @Override
      public Case markLost(UUID id) {
        return updatedCase != null ? updatedCase : createdCase;
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(new CaseController(testService))
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Nested
  @DisplayName("POST /api/v1/cases")
  class Create {

    @Test
    @DisplayName("creates case from project offer")
    void createCase() throws Exception {
      Map<String, Object> body = Map.of(
        "projectOfferId",
        OFFER_ID.toString(),
        "caseType",
        "APPLICATION"
      );

      mockMvc
        .perform(
          post("/api/v1/cases")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(CASE_ID.toString()))
        .andExpect(jsonPath("$.projectOfferId").value(OFFER_ID.toString()))
        .andExpect(jsonPath("$.caseType").value("APPLICATION"))
        .andExpect(jsonPath("$.status").value("NEW"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/cases/{id}")
  class GetById {

    @Test
    @DisplayName("returns 200 when case found")
    void found() throws Exception {
      mockMvc
        .perform(get("/api/v1/cases/{id}", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(CASE_ID.toString()));
    }

    @Test
    @DisplayName("returns 404 when case not found")
    void notFound() throws Exception {
      mockMvc
        .perform(
          get(
            "/api/v1/cases/{id}",
            UUID.fromString("00000000-0000-0000-0000-000000000000")
          )
        )
        .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/cases/not-a-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/match")
  class StartMatching {

    @Test
    @DisplayName("starts matching for a case")
    void startMatching() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setStatus(CaseStatus.MATCHING);

      mockMvc
        .perform(post("/api/v1/cases/{id}/match", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("MATCHING"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/assign-provider")
  class AssignProvider {

    @Test
    @DisplayName("assigns provider to case")
    void assignProvider() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setProviderProfileId(PROVIDER_ID);

      Map<String, String> body = Map.of(
        "providerProfileId",
        PROVIDER_ID.toString()
      );

      mockMvc
        .perform(
          post("/api/v1/cases/{id}/assign-provider", CASE_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(
          jsonPath("$.providerProfileId").value(PROVIDER_ID.toString())
        );
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/submit-review")
  class SubmitForReview {

    @Test
    @DisplayName("submits case for review")
    void submitForReview() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setStatus(CaseStatus.REVIEW);

      mockMvc
        .perform(post("/api/v1/cases/{id}/submit-review", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REVIEW"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/approve")
  class Approve {

    @Test
    @DisplayName("approves a case")
    void approve() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setStatus(CaseStatus.APPROVED);

      mockMvc
        .perform(post("/api/v1/cases/{id}/approve", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("APPROVED"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/submit")
  class Submit {

    @Test
    @DisplayName("submits a case")
    void submit() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setStatus(CaseStatus.SUBMITTED);

      mockMvc
        .perform(post("/api/v1/cases/{id}/submit", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/won")
  class MarkWon {

    @Test
    @DisplayName("marks case as won")
    void markWon() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setStatus(CaseStatus.WON);

      mockMvc
        .perform(post("/api/v1/cases/{id}/won", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("WON"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{id}/lost")
  class MarkLost {

    @Test
    @DisplayName("marks case as lost")
    void markLost() throws Exception {
      updatedCase = new Case().setId(CASE_ID).setStatus(CaseStatus.LOST);

      mockMvc
        .perform(post("/api/v1/cases/{id}/lost", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("LOST"));
    }
  }
}
