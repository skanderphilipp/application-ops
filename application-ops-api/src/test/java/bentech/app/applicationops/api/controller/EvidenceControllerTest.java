// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.EvidenceItem;
import bentech.app.applicationops.core.domain.SkillEvidence;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import bentech.app.applicationops.core.domain.enums.SkillRecency;
import bentech.app.applicationops.core.domain.enums.SkillStrength;
import bentech.app.applicationops.core.service.EvidenceService;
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

@DisplayName("EvidenceController")
class EvidenceControllerTest {

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  private static final UUID PROVIDER_ID = UUID.randomUUID();
  private static final UUID EVIDENCE_ID = UUID.randomUUID();
  private static final UUID SKILL_EVIDENCE_ID = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    var testService = new EvidenceService(null, null) {
      @Override
      public EvidenceItem createEvidence(
        UUID providerProfileId,
        EvidenceType type,
        String title,
        String description,
        List<String> skillConceptIds,
        Double confidence
      ) {
        return new EvidenceItem()
          .setId(EVIDENCE_ID)
          .setProviderProfileId(PROVIDER_ID)
          .setEvidenceType(EvidenceType.PROJECT_REPORT)
          .setTitle("Spring Boot Migration Project")
          .setDescription("Led migration from monolith to microservices")
          .setRelatedSkillConceptIds(List.of("SKILL_JAVA", "SKILL_SPRING"))
          .setConfidence(0.95);
      }

      @Override
      public List<EvidenceItem> findByProvider(UUID providerProfileId) {
        return List.of(
          new EvidenceItem()
            .setId(EVIDENCE_ID)
            .setProviderProfileId(PROVIDER_ID)
            .setEvidenceType(EvidenceType.CERTIFICATION)
            .setTitle("AWS Solutions Architect")
        );
      }

      @Override
      public SkillEvidence assertSkill(
        UUID providerProfileId,
        String skillConceptId,
        SkillStrength strength,
        SkillRecency recency,
        List<UUID> evidenceItemIds,
        Double confidence
      ) {
        return new SkillEvidence()
          .setId(SKILL_EVIDENCE_ID)
          .setProviderProfileId(PROVIDER_ID)
          .setSkillConceptId("SKILL_JAVA")
          .setStrength(SkillStrength.STRONG)
          .setRecency(SkillRecency.CURRENT)
          .setConfidence(0.9);
      }

      @Override
      public List<SkillEvidence> findSkillsByProvider(UUID providerProfileId) {
        return List.of(
          new SkillEvidence()
            .setId(SKILL_EVIDENCE_ID)
            .setProviderProfileId(PROVIDER_ID)
            .setSkillConceptId("SKILL_JAVA")
            .setStrength(SkillStrength.STRONG)
            .setRecency(SkillRecency.CURRENT)
        );
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(
      new EvidenceController(testService)
    )
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Nested
  @DisplayName("POST /api/v1/providers/{providerId}/evidence")
  class CreateEvidence {

    @Test
    @DisplayName("creates an evidence item for a provider")
    void createEvidence() throws Exception {
      Map<String, Object> body = Map.of(
        "evidenceType",
        "PROJECT_REPORT",
        "title",
        "Spring Boot Migration Project",
        "description",
        "Led migration from monolith to microservices",
        "skillConceptIds",
        List.of("SKILL_JAVA", "SKILL_SPRING"),
        "confidence",
        0.95
      );

      mockMvc
        .perform(
          post("/api/v1/providers/{providerId}/evidence", PROVIDER_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(EVIDENCE_ID.toString()))
        .andExpect(jsonPath("$.title").value("Spring Boot Migration Project"))
        .andExpect(jsonPath("$.evidenceType").value("PROJECT_REPORT"));
    }

    @Test
    @DisplayName("POST with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(
          post("/api/v1/providers/not-a-uuid/evidence")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}")
        )
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/providers/{providerId}/evidence")
  class ListEvidence {

    @Test
    @DisplayName("lists evidence items for a provider")
    void listEvidence() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/{providerId}/evidence", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].title").value("AWS Solutions Architect"));
    }

    @Test
    @DisplayName("GET with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/not-a-uuid/evidence"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("POST /api/v1/providers/{providerId}/skills")
  class AssertSkill {

    @Test
    @DisplayName("asserts a skill for a provider with evidence backing")
    void assertSkill() throws Exception {
      Map<String, Object> body = Map.of(
        "skillConceptId",
        "SKILL_JAVA",
        "strength",
        "STRONG",
        "recency",
        "CURRENT",
        "evidenceItemIds",
        List.of(),
        "confidence",
        0.9
      );

      mockMvc
        .perform(
          post("/api/v1/providers/{providerId}/skills", PROVIDER_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(SKILL_EVIDENCE_ID.toString()))
        .andExpect(jsonPath("$.skillConceptId").value("SKILL_JAVA"))
        .andExpect(jsonPath("$.strength").value("STRONG"));
    }

    @Test
    @DisplayName("POST with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(
          post("/api/v1/providers/not-a-uuid/skills")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}")
        )
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/providers/{providerId}/skills")
  class ListSkills {

    @Test
    @DisplayName("lists skill evidence for a provider")
    void listSkills() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/{providerId}/skills", PROVIDER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].skillConceptId").value("SKILL_JAVA"));
    }

    @Test
    @DisplayName("GET with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/not-a-uuid/skills"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }
}
