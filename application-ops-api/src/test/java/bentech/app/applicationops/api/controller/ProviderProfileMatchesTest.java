// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.MatchResult;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.service.MatchingService;
import bentech.app.applicationops.core.service.MatchingService.SkillGapSummary;
import bentech.app.applicationops.core.service.ProviderProfileService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("ProviderProfileMatches")
class ProviderProfileMatchesTest {

  private MockMvc mockMvc;
  private List<MatchResult> stubMatches = List.of();
  private List<SkillGapSummary> stubGaps = List.of();
  private UUID lastProviderId;
  private double lastMinScore;

  private static final UUID PROVIDER_ID = UUID.fromString(
    "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
  );

  @BeforeEach
  void setUp() {
    var testService = createStubService();
    var stubMatching = new MatchingService(
      null,
      null,
      null,
      null,
      null,
      null,
      null,
      null
    ) {
      @Override
      public List<MatchResult> findMatchesForProvider(
        UUID providerId,
        double minScore
      ) {
        lastProviderId = providerId;
        lastMinScore = minScore;
        return stubMatches;
      }

      @Override
      public List<SkillGapSummary> analyzeSkillGaps(
        UUID providerId,
        double minScore
      ) {
        lastProviderId = providerId;
        lastMinScore = minScore;
        return stubGaps;
      }
    };
    mockMvc = MockMvcBuilders.standaloneSetup(
      new ProviderProfileController(testService, stubMatching)
    )
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  private static ProviderProfileService createStubService() {
    return new ProviderProfileService(null, null) {
      @Override
      public Optional<ProviderProfile> findById(UUID id) {
        return Optional.of(
          new ProviderProfile()
            .setId(PROVIDER_ID)
            .setType(ProviderType.INDIVIDUAL_FREELANCER)
            .setFullName("Test Provider")
            .setSkills(List.of("Java"))
            .setSummary("Test")
            .setStatus(ProfileStatus.ACTIVE)
        );
      }

      @Override
      public ProviderProfile create(ProviderProfile profile) {
        return profile.setId(PROVIDER_ID);
      }

      @Override
      public List<ProviderProfile> findAll() {
        return List.of();
      }

      @Override
      public List<ProviderProfile> findByType(ProviderType type) {
        return List.of();
      }

      @Override
      public ProviderProfile update(UUID id, ProviderProfile update) {
        return update.setId(id);
      }

      @Override
      public void deactivate(UUID id) {}
    };
  }

  private static void record(SkillGapSummary gap, double score, UUID offerId) {
    try {
      var m = SkillGapSummary.class.getDeclaredMethod(
        "record",
        double.class,
        UUID.class
      );
      m.setAccessible(true);
      m.invoke(gap, score, offerId);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static MatchResult matchResult(double score) {
    return new MatchResult()
      .setId(UUID.randomUUID())
      .setMatchRunId(UUID.randomUUID())
      .setProviderProfileId(PROVIDER_ID)
      .setProjectOfferId(UUID.randomUUID())
      .setOverallScore(score)
      .setRequirementScore(0.8)
      .setExperienceScore(0.7)
      .setCapacityScore(0.6)
      .setMatchingPoints(List.of("java", "spring_framework"))
      .setGaps(List.of("kubernetes"))
      .setHighlights(List.of("5+ Jahre Erfahrung"))
      .setMatchRationale("Strong match on Java and Spring.");
  }

  @Nested
  @DisplayName("GET /api/v1/providers/{id}/matches")
  class GetMatches {

    @Test
    @DisplayName("returns match results with correct JSON structure")
    void returnsMatches() throws Exception {
      stubMatches = List.of(matchResult(0.85));

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/matches", PROVIDER_ID).param(
            "minScore",
            "0.3"
          )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].overallScore").value(0.85))
        .andExpect(jsonPath("$[0].requirementScore").value(0.8))
        .andExpect(jsonPath("$[0].experienceScore").value(0.7))
        .andExpect(jsonPath("$[0].capacityScore").value(0.6))
        .andExpect(jsonPath("$[0].offerId").isNotEmpty())
        .andExpect(jsonPath("$[0].matchingPoints").isArray())
        .andExpect(jsonPath("$[0].gaps").isArray())
        .andExpect(jsonPath("$[0].rationale").isString());
    }

    @Test
    @DisplayName("returns empty array when no matches found")
    void returnsEmptyArray() throws Exception {
      stubMatches = List.of();

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/matches", PROVIDER_ID).param(
            "minScore",
            "0.3"
          )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("default minScore is 0.3")
    void defaultMinScore() throws Exception {
      stubMatches = List.of(matchResult(0.5));

      mockMvc
        .perform(get("/api/v1/providers/{id}/matches", PROVIDER_ID))
        .andExpect(status().isOk());

      assertThat(lastMinScore).isEqualTo(0.3);
    }

    @Test
    @DisplayName("custom minScore parameter is passed through")
    void customMinScore() throws Exception {
      stubMatches = List.of();

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/matches", PROVIDER_ID).param(
            "minScore",
            "0.7"
          )
        )
        .andExpect(status().isOk());

      assertThat(lastMinScore).isEqualTo(0.7);
    }

    @Test
    @DisplayName("Adversarial: malformed UUID returns 400 INVALID_UUID")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/not-a-uuid/matches"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }

    @Test
    @DisplayName("Adversarial: negative minScore still works")
    void negativeMinScore() throws Exception {
      stubMatches = List.of();

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/matches", PROVIDER_ID).param(
            "minScore",
            "-1"
          )
        )
        .andExpect(status().isOk());

      assertThat(lastMinScore).isEqualTo(-1.0);
    }

    @Test
    @DisplayName("Adversarial: minScore > 1.0 still works")
    void minScoreAboveOne() throws Exception {
      stubMatches = List.of();

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/matches", PROVIDER_ID).param(
            "minScore",
            "2.0"
          )
        )
        .andExpect(status().isOk());

      assertThat(lastMinScore).isEqualTo(2.0);
    }
  }

  @Nested
  @DisplayName("GET /api/v1/providers/{id}/skill-gaps")
  class GetSkillGaps {

    @Test
    @DisplayName("returns ranked skill gaps with impact field")
    void returnsSkillGaps() throws Exception {
      var gap1 = new SkillGapSummary("kubernetes");
      record(gap1, 0.6, UUID.randomUUID());
      record(gap1, 0.5, UUID.randomUUID());
      record(gap1, 0.55, UUID.randomUUID());
      record(gap1, 0.5, UUID.randomUUID());

      var gap2 = new SkillGapSummary("aws");
      record(gap2, 0.4, UUID.randomUUID());
      record(gap2, 0.45, UUID.randomUUID());

      var gap3 = new SkillGapSummary("docker");
      record(gap3, 0.3, UUID.randomUUID());

      stubGaps = List.of(gap1, gap2, gap3);

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/skill-gaps", PROVIDER_ID).param(
            "minScore",
            "0.3"
          )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(3))
        .andExpect(jsonPath("$[0].skill").value("kubernetes"))
        .andExpect(jsonPath("$[0].gapCount").value(4))
        .andExpect(jsonPath("$[0].impact").value("HIGH"))
        .andExpect(jsonPath("$[1].skill").value("aws"))
        .andExpect(jsonPath("$[1].impact").value("MEDIUM"))
        .andExpect(jsonPath("$[2].skill").value("docker"))
        .andExpect(jsonPath("$[2].impact").value("LOW"));
    }

    @Test
    @DisplayName("returns empty array when no gaps found")
    void returnsEmptyGaps() throws Exception {
      stubGaps = List.of();

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/skill-gaps", PROVIDER_ID).param(
            "minScore",
            "0.3"
          )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("impact = MEDIUM when gapCount is 2")
    void mediumImpact() throws Exception {
      var gap = new SkillGapSummary("aws");
      record(gap, 0.4, UUID.randomUUID());
      record(gap, 0.5, UUID.randomUUID());
      stubGaps = List.of(gap);

      mockMvc
        .perform(get("/api/v1/providers/{id}/skill-gaps", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].impact").value("MEDIUM"));
    }

    @Test
    @DisplayName("avgScoreWhenMissing is rounded to 2 decimals")
    void avgScoreRounded() throws Exception {
      var gap = new SkillGapSummary("java");
      record(gap, 0.678, UUID.randomUUID());
      stubGaps = List.of(gap);

      mockMvc
        .perform(get("/api/v1/providers/{id}/skill-gaps", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].avgScoreWhenMissing").value(0.68));
    }

    @Test
    @DisplayName("affectedOfferCount is correct")
    void affectedOfferCount() throws Exception {
      var offer1 = UUID.randomUUID();
      var offer2 = UUID.randomUUID();
      var gap = new SkillGapSummary("kubernetes");
      record(gap, 0.6, offer1);
      record(gap, 0.5, offer2);
      stubGaps = List.of(gap);

      mockMvc
        .perform(get("/api/v1/providers/{id}/skill-gaps", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].affectedOfferCount").value(2));
    }
  }

  @Nested
  @DisplayName("MatchResult JSON structure")
  class MatchResultJsonStructure {

    @Test
    @DisplayName("match result JSON contains all required fields")
    void allFieldsPresent() throws Exception {
      stubMatches = List.of(
        new MatchResult()
          .setId(UUID.randomUUID())
          .setMatchRunId(UUID.randomUUID())
          .setProviderProfileId(PROVIDER_ID)
          .setProjectOfferId(UUID.randomUUID())
          .setOverallScore(0.92)
          .setRequirementScore(0.9)
          .setExperienceScore(0.85)
          .setCapacityScore(0.7)
          .setMatchingPoints(List.of("java", "spring"))
          .setGaps(List.of("kubernetes"))
          .setHighlights(List.of("10+ Jahre Erfahrung"))
          .setMatchRationale("Excellent Java skills.")
      );

      mockMvc
        .perform(
          get("/api/v1/providers/{id}/matches", PROVIDER_ID).param(
            "minScore",
            "0.3"
          )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].overallScore").value(0.92))
        .andExpect(jsonPath("$[0].requirementScore").value(0.9))
        .andExpect(jsonPath("$[0].experienceScore").value(0.85))
        .andExpect(jsonPath("$[0].capacityScore").value(0.7))
        .andExpect(jsonPath("$[0].matchingPoints").isArray())
        .andExpect(jsonPath("$[0].gaps").isArray())
        .andExpect(jsonPath("$[0].rationale").isString());
    }

    @Test
    @DisplayName("gaps field is a JSON array, not null")
    void gapsIsArray() throws Exception {
      stubMatches = List.of(
        new MatchResult()
          .setId(UUID.randomUUID())
          .setMatchRunId(UUID.randomUUID())
          .setProviderProfileId(PROVIDER_ID)
          .setProjectOfferId(UUID.randomUUID())
          .setOverallScore(0.8)
          .setRequirementScore(0.5)
          .setExperienceScore(0.5)
          .setCapacityScore(0.5)
          .setGaps(List.of("skill_a", "skill_b"))
          .setMatchingPoints(List.of())
          .setMatchRationale("ok")
      );

      mockMvc
        .perform(get("/api/v1/providers/{id}/matches", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].gaps").isArray())
        .andExpect(jsonPath("$[0].gaps.length()").value(2));
    }

    @Test
    @DisplayName("matchingPoints field is a JSON array, not null")
    void matchingPointsIsArray() throws Exception {
      stubMatches = List.of(
        new MatchResult()
          .setId(UUID.randomUUID())
          .setMatchRunId(UUID.randomUUID())
          .setProviderProfileId(PROVIDER_ID)
          .setProjectOfferId(UUID.randomUUID())
          .setOverallScore(0.8)
          .setRequirementScore(0.5)
          .setExperienceScore(0.5)
          .setCapacityScore(0.5)
          .setMatchingPoints(List.of("java", "spring"))
          .setGaps(List.of())
          .setMatchRationale("ok")
      );

      mockMvc
        .perform(get("/api/v1/providers/{id}/matches", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].matchingPoints").isArray())
        .andExpect(jsonPath("$[0].matchingPoints.length()").value(2));
    }
  }
}
