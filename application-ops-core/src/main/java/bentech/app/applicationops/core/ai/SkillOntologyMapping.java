// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Normalisiert Skill-Namen: lowercase, Alias-Auflösung, Slug-Generierung.
 * KEIN hartgecodeter Skill-Katalog — nur syntaktische Normalisierung.
 * Die semantische Extraktion übernimmt SkillExtractionService.
 *
 * <p>Zweistufige Normalisierung:
 * <ol>
 *   <li><b>Known-alias lookup</b> — Static map + DB-loaded aliases for
 *       frequently seen skills (e.g. "aws" → "amazon_web_services").</li>
 *   <li><b>LLM-based fallback</b> — For unknown skills, delegates to the LLM
 *       to produce a standardized slug. This catches abbreviations,
 *       alternative phrasings, and multi-word certifications (e.g.
 *       "Certified Kubernetes Application Developer" → "ckad").</li>
 * </ol>
 *
 */
@Component
public class SkillOntologyMapping {

  private static final Logger log = LoggerFactory.getLogger(
    SkillOntologyMapping.class
  );
  private final AiClient llmClient;

  /** Known aliases. Augmented at runtime via DB. */
  private static final Map<String, String> KNOWN_ALIASES;

  private static final String NORMALIZE_SKILL_PROMPT = """
    Normalisiere den folgenden Skill-Namen auf einen standardisierten,
    maschinenlesbaren Slug.

    Regeln:
    - Verwende snake_case (z. B. "spring_boot")
    - Löse Abkürzungen auf wenn möglich (z. B. "CKAD" → "ckad" bleibt ID,
      aber "Certified Kubernetes Application Developer" → "ckad")
    - Keine Leerzeichen, keine Sonderzeichen außer Underscores
    - Keine Versionsnummern (nicht "react_18", sondern "react_js")
    - Wenn unsicher: lowercase + spaces → underscores

    Antworte NUR mit dem Slug, kein JSON, keine Erklärung.

    Skill: %s
    """;

  static {
    var m = new HashMap<String, String>();
    m.put("spring boot", "spring_boot");
    m.put("spring framework", "spring_framework");
    m.put("spring", "spring_framework");
    m.put("ai", "artificial_intelligence");
    m.put("artificial intelligence", "artificial_intelligence");
    m.put("llm", "large_language_models");
    m.put("large language model", "large_language_models");
    m.put("genai", "generative_ai");
    m.put("generative ai", "generative_ai");
    m.put("k8s", "kubernetes");
    m.put("aws", "amazon_web_services");
    m.put("gcp", "google_cloud_platform");
    m.put("azure", "microsoft_azure");
    m.put("react", "react_js");
    m.put("reactjs", "react_js");
    m.put("node", "node_js");
    m.put("nodejs", "node_js");
    KNOWN_ALIASES = Collections.unmodifiableMap(m);
  }

  public SkillOntologyMapping(
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) AiClient llmClient
  ) {
    this.llmClient = llmClient;
  }

  /**
   * Mappt einen Rohtext-Skill auf ein Ontologie-Konzept.
   * Stufe 1: Alias-Tabelle. Stufe 2: LLM-basierte Normalisierung.
   */
  public String map(String rawSkill) {
    String key = rawSkill.toLowerCase().trim();
    String concept = KNOWN_ALIASES.get(key);
    if (concept != null) {
      log.debug("Skill mapped (alias): {} → {}", rawSkill, concept);
      return concept;
    }

    // Try LLM-based normalization
    if (llmClient != null) {
      try {
        String prompt = NORMALIZE_SKILL_PROMPT.formatted(rawSkill);
        String normalized = llmClient
          .complete("normalize_skill_v1", prompt)
          .trim()
          .toLowerCase();
        // Sanitize: only allow a-z, 0-9, underscores
        normalized = normalized.replaceAll("[^a-z0-9_]", "_");
        normalized = normalized.replaceAll("_+", "_");
        normalized = normalized.replaceAll("(^_|_$)", "");

        if (!normalized.isBlank() && !normalized.equals(key)) {
          log.info("Skill normalized via LLM: {} → {}", rawSkill, normalized);
          return normalized;
        }
      } catch (Exception e) {
        log.warn(
          "LLM normalization failed for '{}', falling back to slug: {}",
          rawSkill,
          e.getMessage()
        );
      }
    }

    // Fallback: regex slug
    String slug = key.replaceAll("[^a-z0-9]+", "_").replaceAll("_+", "_");
    log.debug("Skill not in ontology, using slug: {} → {}", rawSkill, slug);
    return slug;
  }

  /**
   * Batch-Mapping für eine Liste von Skills.
   */
  public List<String> mapAll(List<String> rawSkills) {
    return rawSkills.stream().map(this::map).distinct().toList();
  }
}
