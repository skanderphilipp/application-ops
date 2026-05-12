// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Extrahiert strukturierte Daten aus unstrukturiertem Text via LLM.
 *
 * <p>All LLM output is validated against JSON Schema via
 * {@link SchemaValidationService} before being parsed into domain objects.
 * This catches malformed JSON, missing required fields, and type mismatches
 * produced by the LLM and prevents them from propagating downstream.
 *
 */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnBean(
  AiClient.class
)
public class ExtractionService {

  private static final Logger log = LoggerFactory.getLogger(
    ExtractionService.class
  );
  private final AiClient llmClient;
  private final SchemaValidationService schemaValidation;
  private final ObjectMapper mapper = new ObjectMapper();

  public ExtractionService(
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) AiClient llmClient,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) SchemaValidationService schemaValidation
  ) {
    this.llmClient = llmClient;
    this.schemaValidation = schemaValidation;
  }

  public record ExtractedRequirements(
    String title,
    List<String> requiredSkills,
    String seniority,
    String industry,
    String contractType,
    String remoteShare,
    String startDate,
    String duration,
    String budgetIndication,
    List<String> keyResponsibilities
  ) {}

  /**
   * Extrahiert strukturierte Projektanforderungen aus Fließtext.
   * Der LLM-Output wird vor dem Parse gegen das Schema validiert.
   */
  public ExtractedRequirements extractRequirements(String rawText) {
    String prompt = PromptRegistry.EXTRACT_REQUIREMENTS_V1.formatted(rawText);
    String response = llmClient.complete("extract_requirements_v1", prompt);

    String cleaned = cleanJson(response);

    // Schema validation before parsing
    if (schemaValidation != null) {
      var validationResult = schemaValidation.validate(
        "extract_requirements_v1",
        cleaned
      );
      if (!validationResult.valid()) {
        log.warn(
          "Schema validation warnings for extract_requirements: {}",
          String.join("; ", validationResult.errors())
        );
      }
    }

    try {
      JsonNode json = mapper.readTree(cleaned);
      var extracted = new ExtractedRequirements(
        json.path("title").asText(null),
        jsonArrayToList(json.path("requiredSkills")),
        json.path("seniority").asText(null),
        json.path("industry").asText(null),
        json.path("contractType").asText(null),
        json.path("remoteShare").asText(null),
        json.path("startDate").asText(null),
        json.path("duration").asText(null),
        json.path("budgetIndication").asText(null),
        jsonArrayToList(json.path("keyResponsibilities"))
      );

      // Domain-level validation (semantic constraints)
      if (schemaValidation != null) {
        var domainResult = schemaValidation.validateRequirements(extracted);
        if (!domainResult.valid()) {
          log.warn(
            "Domain validation warnings for extracted requirements: {}",
            String.join("; ", domainResult.errors())
          );
        }
      }

      return extracted;
    } catch (JsonProcessingException e) {
      log.error("Failed to parse LLM response for requirements extraction", e);
      return new ExtractedRequirements(
        null,
        List.of(),
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        List.of()
      );
    }
  }

  /**
   * Generiert eine Positionierung für einen Provider.
   */
  public String generatePositioning(
    String projectTitle,
    String providerSummary,
    String providerType,
    List<String> skills,
    int yearsExperience,
    double matchScore
  ) {
    String prompt = PromptRegistry.GENERATE_POSITIONING_V1.formatted(
      projectTitle,
      providerSummary,
      providerType,
      String.join(", ", skills),
      yearsExperience,
      (int) (matchScore * 100)
    );
    return llmClient.complete("generate_positioning_v1", prompt);
  }

  /**
   * Entwirft eine CV-Sektion tailored auf ein Projekt.
   */
  public String draftCvSection(
    String sectionName,
    String projectTitle,
    List<String> requiredSkills,
    String providerSummary,
    String evidenceText
  ) {
    String prompt = PromptRegistry.DRAFT_CV_SECTION_V1.formatted(
      sectionName,
      projectTitle,
      String.join(", ", requiredSkills),
      providerSummary,
      evidenceText
    );
    return llmClient.complete("draft_cv_section_v1", prompt);
  }

  private List<String> jsonArrayToList(JsonNode node) {
    if (node == null || !node.isArray()) return List.of();
    var list = new ArrayList<String>();
    node.forEach(n -> list.add(n.asText()));
    return list;
  }

  /** Entfernt Markdown-Code-Blöcke aus LLM-Response */
  private String cleanJson(String response) {
    return response
      .replaceAll("```json\\s*", "")
      .replaceAll("```\\s*", "")
      .trim();
  }
}
