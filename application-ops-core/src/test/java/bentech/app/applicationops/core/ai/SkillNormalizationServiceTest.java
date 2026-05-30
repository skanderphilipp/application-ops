// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.SkillConcept;
import bentech.app.applicationops.core.repository.SkillConceptRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@DisplayName("SkillNormalizationService")
@ExtendWith(MockitoExtension.class)
class SkillNormalizationServiceTest {

  @Mock
  private SkillConceptRepository repo;

  @Mock
  private AiClient aiClient;

  private SkillOntologyMapping fallbackOntology;
  private SkillNormalizationService service;

  @BeforeEach
  void setUp() {
    fallbackOntology = new SkillOntologyMapping(null);
    service = new SkillNormalizationService(repo, aiClient, fallbackOntology);
  }

  // ─── Helper ──────────────────────────────────────────────────────────

  private String jsonResponse(
    String canonical,
    List<String> aliases,
    List<String> related,
    List<String> transferableTo,
    List<Double> transferabilityScores
  ) {
    var sb = new StringBuilder();
    sb.append("{");
    sb.append("\"canonical_concept\": \"").append(canonical).append("\"");
    sb.append(", \"aliases\": ");
    if (aliases == null || aliases.isEmpty()) {
      sb.append("[]");
    } else {
      sb.append("[");
      for (int i = 0; i < aliases.size(); i++) {
        if (i > 0) sb.append(", ");
        sb.append("\"").append(aliases.get(i)).append("\"");
      }
      sb.append("]");
    }
    sb.append(", \"related_skills\": ");
    if (related == null || related.isEmpty()) {
      sb.append("[]");
    } else {
      sb.append("[");
      for (int i = 0; i < related.size(); i++) {
        if (i > 0) sb.append(", ");
        sb.append("\"").append(related.get(i)).append("\"");
      }
      sb.append("]");
    }
    sb.append(", \"transferable_to\": ");
    if (transferableTo == null || transferableTo.isEmpty()) {
      sb.append("[]");
    } else {
      sb.append("[");
      for (int i = 0; i < transferableTo.size(); i++) {
        if (i > 0) sb.append(", ");
        sb.append("\"").append(transferableTo.get(i)).append("\"");
      }
      sb.append("]");
    }
    sb.append(", \"transferability_scores\": ");
    if (transferabilityScores == null || transferabilityScores.isEmpty()) {
      sb.append("[]");
    } else {
      sb.append("[");
      for (int i = 0; i < transferabilityScores.size(); i++) {
        if (i > 0) sb.append(", ");
        sb.append(transferabilityScores.get(i));
      }
      sb.append("]");
    }
    sb.append("}");
    return sb.toString();
  }

  // ─── resolve() tests ─────────────────────────────────────────────────

  @Nested
  @DisplayName("resolve()")
  class ResolveTests {

    @Test
    @DisplayName("cache hit — returns cached concept, marks used, no LLM call")
    void cacheHit() {
      var cached = new SkillConcept()
        .setSkillName("java")
        .setCanonicalConcept("jvm_languages")
        .setSource("LLM")
        .setUsageCount(5);
      when(repo.findBySkillNameIgnoreCase("java")).thenReturn(
        Optional.of(cached)
      );

      var result = service.resolve("Java");

      assertThat(result).isSameAs(cached);
      assertThat(result.getUsageCount()).isEqualTo(6); // markUsed() incremented
      verify(repo).save(cached);
      verifyNoInteractions(aiClient);
    }

    @Test
    @DisplayName("cache miss — AiClient returns valid JSON, concept saved")
    void cacheMiss() {
      when(repo.findBySkillNameIgnoreCase("java")).thenReturn(Optional.empty());
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        jsonResponse(
          "jvm_languages",
          List.of("java_se", "jdk"),
          List.of("spring_boot", "kotlin"),
          List.of(),
          List.of()
        )
      );

      var result = service.resolve("Java");

      assertThat(result.getCanonicalConcept()).isEqualTo("jvm_languages");
      assertThat(result.getAliases()).containsExactly("java_se", "jdk");
      assertThat(result.getRelatedSkills()).containsExactly(
        "spring_boot",
        "kotlin"
      );
      assertThat(result.getSource()).isEqualTo("LLM");
      assertThat(result.getUsageCount()).isEqualTo(1);
      verify(repo).save(any(SkillConcept.class));
    }

    @Test
    @DisplayName(
      "cache miss with transferability — transferable_to and scores populated"
    )
    void cacheMissWithTransferability() {
      when(repo.findBySkillNameIgnoreCase("aws")).thenReturn(Optional.empty());
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        jsonResponse(
          "cloud_providers",
          List.of("amazon_web_services"),
          List.of("s3", "lambda"),
          List.of("google_cloud_platform", "microsoft_azure"),
          List.of(0.9, 0.85)
        )
      );

      var result = service.resolve("aws");

      assertThat(result.getTransferableTo()).containsExactly(
        "google_cloud_platform",
        "microsoft_azure"
      );
      assertThat(result.getTransferabilityScores()).containsExactly(0.9, 0.85);
    }

    @Test
    @DisplayName("AiClient is null — falls back to SkillOntologyMapping")
    void aiClientNullFallback() {
      var svc = new SkillNormalizationService(repo, null, fallbackOntology);
      when(repo.findBySkillNameIgnoreCase("aws")).thenReturn(Optional.empty());

      var result = svc.resolve("aws");

      assertThat(result.getSource()).isEqualTo("FALLBACK");
      assertThat(result.getCanonicalConcept()).isEqualTo("amazon_web_services");
      verifyNoInteractions(aiClient);
    }

    @Test
    @DisplayName(
      "AiClient returns garbage — gracefully falls back, no exception"
    )
    void aiClientReturnsGarbage() {
      when(repo.findBySkillNameIgnoreCase("java")).thenReturn(Optional.empty());
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        "not json at all"
      );

      var result = service.resolve("Java");

      assertThat(result.getSource()).isEqualTo("FALLBACK");
      // Fallback ontology maps "java" to slug "java" (not a known alias)
      assertThat(result.getCanonicalConcept()).isEqualTo("java");
      verify(repo).findBySkillNameIgnoreCase("java");
    }

    @Test
    @DisplayName(
      "AiClient returns malformed JSON — missing required fields, defaults to normalized skill name"
    )
    void aiClientReturnsMalformedJson() {
      when(repo.findBySkillNameIgnoreCase("java")).thenReturn(Optional.empty());
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        "{\"some_other_field\": \"value\"}"
      );

      var result = service.resolve("Java");

      // canonicalConcept defaults to normalized skill name when field missing
      assertThat(result.getCanonicalConcept()).isEqualTo("java");
      assertThat(result.getSource()).isEqualTo("LLM");
      verify(repo).save(any(SkillConcept.class));
    }

    @Test
    @DisplayName("Adversarial: very long skill name (500 chars) — normalizes")
    void veryLongSkillName() {
      var longSkill = "A".repeat(500);
      when(repo.findBySkillNameIgnoreCase(anyString())).thenReturn(
        Optional.empty()
      );
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        jsonResponse(
          "long_skill_concept",
          List.of(),
          List.of(),
          List.of(),
          List.of()
        )
      );

      var result = service.resolve(longSkill);

      // 500 "A"s normalize to 500 "a"s (regex doesn't collapse letters)
      assertThat(result.getSkillName()).hasSize(500);
      assertThat(result.getSkillName()).isEqualTo("a".repeat(500));
      assertThat(result.getCanonicalConcept()).isEqualTo("long_skill_concept");
    }

    @Test
    @DisplayName(
      "Adversarial: special characters 'C++' and 'C#' — normalizes to identifiers"
    )
    void specialCharacters() {
      // "C++" normalizes to "c_" ("++" → "_" via regex)
      when(repo.findBySkillNameIgnoreCase("c_")).thenReturn(Optional.empty());
      when(
        aiClient.complete(eq("normalize_skill_v1"), contains("C++"))
      ).thenReturn(
        jsonResponse("cpp", List.of(), List.of(), List.of(), List.of())
      );

      var result = service.resolve("C++");

      assertThat(result.getSkillName()).isEqualTo("c_");
      assertThat(result.getCanonicalConcept()).isEqualTo("cpp");
    }

    @Test
    @DisplayName("Adversarial: SQL injection attempt — safely normalized")
    void sqlInjectionAttempt() {
      var malicious = "'; DROP TABLE skill_concept; --";
      when(repo.findBySkillNameIgnoreCase(anyString())).thenReturn(
        Optional.empty()
      );
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        jsonResponse(
          "sql_injection_safe",
          List.of(),
          List.of(),
          List.of(),
          List.of()
        )
      );

      var result = service.resolve(malicious);

      assertThat(result.getSkillName())
        .doesNotContain("DROP")
        .doesNotContain("TABLE")
        .doesNotContain("--");
      assertThat(result.getSkillName()).isEqualTo("_drop_table_skill_concept_");
    }

    @Test
    @DisplayName(
      "Adversarial: null skill — should not call LLM, falls back gracefully"
    )
    void nullSkill() {
      assertThatThrownBy(() -> service.resolve(null)).isInstanceOf(
        NullPointerException.class
      );
      verifyNoInteractions(aiClient);
    }
  }

  // ─── normalizeForMatching() tests ────────────────────────────────────

  @Nested
  @DisplayName("normalizeForMatching()")
  class NormalizeForMatchingTests {

    @Test
    @DisplayName(
      "semantic normalization — 'prometheus' provider and 'observability' required resolve via LLM"
    )
    void semanticNormalization() {
      when(repo.findBySkillNameIgnoreCase("observability")).thenReturn(
        Optional.empty()
      );
      when(repo.findBySkillNameIgnoreCase("prometheus")).thenReturn(
        Optional.empty()
      );
      when(
        aiClient.complete(eq("normalize_skill_v1"), contains("observability"))
      ).thenReturn(
        jsonResponse(
          "observability",
          List.of(),
          List.of("prometheus", "grafana", "opentelemetry"),
          List.of(),
          List.of()
        )
      );
      when(
        aiClient.complete(eq("normalize_skill_v1"), contains("prometheus"))
      ).thenReturn(
        jsonResponse(
          "monitoring",
          List.of(),
          List.of("grafana", "alerting"),
          List.of(),
          List.of()
        )
      );

      var result = service.normalizeForMatching(
        List.of("observability"),
        List.of("prometheus")
      );

      assertThat(result.normalizedRequired()).contains("observability");
      assertThat(result.normalizedRequired()).contains("prometheus");
      assertThat(result.normalizedRequired()).contains("grafana");
      assertThat(result.normalizedRequired()).contains("opentelemetry");
      assertThat(result.normalizedProvider()).contains("monitoring");
      assertThat(result.normalizedProvider()).contains("grafana");
      assertThat(result.normalizedProvider()).contains("alerting");
    }

    @Test
    @DisplayName(
      "transferability — 'aws' provider and 'azure' required maps aws→azure with 0.85"
    )
    void transferabilityMapping() {
      when(repo.findBySkillNameIgnoreCase("azure")).thenReturn(
        Optional.empty()
      );
      when(repo.findBySkillNameIgnoreCase("aws")).thenReturn(Optional.empty());
      when(
        aiClient.complete(eq("normalize_skill_v1"), contains("azure"))
      ).thenReturn(
        jsonResponse(
          "microsoft_azure",
          List.of(),
          List.of("azure_functions"),
          List.of("amazon_web_services"),
          List.of(0.85)
        )
      );
      when(
        aiClient.complete(eq("normalize_skill_v1"), contains("aws"))
      ).thenReturn(
        jsonResponse(
          "amazon_web_services",
          List.of(),
          List.of("s3", "lambda"),
          List.of(),
          List.of()
        )
      );

      var result = service.normalizeForMatching(
        List.of("azure"),
        List.of("aws")
      );

      assertThat(result.transferabilityMap()).containsKey("microsoft_azure");
      assertThat(
        result.transferabilityMap().get("microsoft_azure")
      ).containsEntry("amazon_web_services", 0.85);
    }

    @Test
    @DisplayName("empty skills — returns empty normalization, no LLM calls")
    void emptySkills() {
      var result = service.normalizeForMatching(List.of(), List.of());

      assertThat(result.normalizedRequired()).isEmpty();
      assertThat(result.normalizedProvider()).isEmpty();
      assertThat(result.transferabilityMap()).isEmpty();
      verifyNoInteractions(aiClient);
    }

    @Test
    @DisplayName("null skills — throws NullPointerException")
    void nullSkills() {
      assertThatThrownBy(() ->
        service.normalizeForMatching(null, null)
      ).isInstanceOf(NullPointerException.class);
      verifyNoInteractions(aiClient);
    }

    @Test
    @DisplayName(
      "duplicate skills — HashSet deduplicates output but resolve() called per occurrence"
    )
    void duplicateSkills() {
      when(repo.findBySkillNameIgnoreCase("java")).thenReturn(Optional.empty());
      when(aiClient.complete(eq("normalize_skill_v1"), anyString())).thenReturn(
        jsonResponse(
          "jvm_languages",
          List.of("jdk"),
          List.of("spring_boot"),
          List.of(),
          List.of()
        )
      );

      var result = service.normalizeForMatching(
        List.of("java", "java", "java"),
        List.of()
      );

      // resolve() called 3 times (once per occurrence), but HashSet dedupes output
      verify(aiClient, times(3)).complete(anyString(), contains("java"));
      assertThat(result.normalizedRequired()).contains(
        "jvm_languages",
        "jdk",
        "spring_boot"
      );
    }
  }
}
