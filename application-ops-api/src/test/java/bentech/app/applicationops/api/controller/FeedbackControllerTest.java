// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.FeedbackItem;
import bentech.app.applicationops.core.service.FeedbackService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("FeedbackController")
class FeedbackControllerTest {

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  private static final UUID CASE_ID = UUID.randomUUID();
  private static final UUID FEEDBACK_ID = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    var testService = new FeedbackService(null, null) {
      @Override
      public FeedbackItem store(FeedbackItem feedback) {
        return new FeedbackItem()
          .setId(FEEDBACK_ID)
          .setCaseId(CASE_ID)
          .setOutcome("LOST")
          .setPrimaryReason("SKILL_GAP")
          .setRating(2)
          .setComment("Missing Kubernetes experience")
          .setReviewerId("reviewer-1");
      }

      @Override
      public List<String> analyze(FeedbackItem f) {
        return List.of("Skill 'Kubernetes' flagged as gap (3 occurrences)");
      }

      @Override
      public List<FeedbackItem> findByCase(UUID caseId) {
        return List.of(
          new FeedbackItem()
            .setId(FEEDBACK_ID)
            .setCaseId(CASE_ID)
            .setOutcome("LOST")
            .setPrimaryReason("SKILL_GAP")
        );
      }

      @Override
      public List<Map<String, Object>> getSkillGaps() {
        return List.of(
          Map.of("skill", "Kubernetes", "gapCount", 5L),
          Map.of("skill", "AWS", "gapCount", 3L)
        );
      }

      @Override
      public List<Map<String, Object>> getReasons() {
        return List.of(
          Map.of("reason", "SKILL_GAP", "count", 10L, "pct", 0.5),
          Map.of("reason", "RATE", "count", 6L, "pct", 0.3)
        );
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(
      new FeedbackController(testService)
    )
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Nested
  @DisplayName("POST /api/v1/cases/{caseId}/feedback")
  class RecordFeedback {

    @Test
    @DisplayName("records feedback and returns insights")
    void recordFeedback() throws Exception {
      Map<String, Object> body = Map.of(
        "outcome",
        "LOST",
        "primaryReason",
        "SKILL_GAP",
        "rating",
        2,
        "comment",
        "Missing Kubernetes experience",
        "reviewerId",
        "reviewer-1",
        "missingSkills",
        List.of("Kubernetes")
      );

      mockMvc
        .perform(
          post("/api/v1/cases/{caseId}/feedback", CASE_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.feedbackId").value(FEEDBACK_ID.toString()))
        .andExpect(jsonPath("$.status").value("RECORDED"))
        .andExpect(jsonPath("$.insights[0]").isString());
    }

    @Test
    @DisplayName("POST with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(
          post("/api/v1/cases/not-a-uuid/feedback")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}")
        )
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/cases/{caseId}/feedback")
  class GetFeedback {

    @Test
    @DisplayName("returns feedback for a case")
    void getFeedback() throws Exception {
      mockMvc
        .perform(get("/api/v1/cases/{caseId}/feedback", CASE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].outcome").value("LOST"));
    }

    @Test
    @DisplayName("GET with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/cases/not-a-uuid/feedback"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/analytics/feedback/skills")
  class GetSkillGaps {

    @Test
    @DisplayName("returns skill gap analytics")
    void getSkillGaps() throws Exception {
      mockMvc
        .perform(get("/api/v1/analytics/feedback/skills"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].skill").value("Kubernetes"))
        .andExpect(jsonPath("$[0].gapCount").value(5));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/analytics/feedback/reasons")
  class GetReasons {

    @Test
    @DisplayName("returns loss reason analytics")
    void getReasons() throws Exception {
      mockMvc
        .perform(get("/api/v1/analytics/feedback/reasons"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].reason").value("SKILL_GAP"))
        .andExpect(jsonPath("$[0].count").value(10));
    }
  }
}
