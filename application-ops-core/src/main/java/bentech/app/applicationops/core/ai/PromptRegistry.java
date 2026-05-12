// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import bentech.app.applicationops.core.repository.PromptTemplateRepository;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Versioned prompt templates — DB-backed with hardcoded fallback.
 *
 */
@Component
public class PromptRegistry {

  private static final Logger log = LoggerFactory.getLogger(
    PromptRegistry.class
  );

  // ── Static prompt constants (must be defined before FALLBACKS) ─

  public static final String EXTRACT_REQUIREMENTS_V1 = """
    Extrahiere strukturierte Projektanforderungen aus dem folgenden Text.
    Antworte NUR als JSON ohne Markdown-Formatierung.

    {
      "title": "string",
      "requiredSkills": ["string"],
      "seniority": "JUNIOR|MID|SENIOR|LEAD|PRINCIPAL",
      "industry": "string",
      "contractType": "freelance|permanent|either",
      "remoteShare": "remote|hybrid|onsite",
      "startDate": "YYYY-MM-DD",
      "duration": "string",
      "budgetIndication": "string",
      "keyResponsibilities": ["string"]
    }

    Text:
    %s
    """;

  public static final String GENERATE_POSITIONING_V1 = """
    Erstelle eine Positionierung für einen Provider basierend auf den
    Projektanforderungen und dem Provider-Profil.

    Projekt: %s
    Provider: %s (Typ: %s)
    Skills: %s
    Erfahrung: %d Jahre
    Match-Score: %.0f%%

    Die Positionierung soll erklären, warum dieser Provider besonders
    gut zum Projekt passt. Maximal 3 Absätze. Fokussiere auf konkrete
    Belege, nicht auf generische Floskeln.

    Antworte NUR mit dem Positionierungstext, kein JSON.
    """;

  public static final String DRAFT_CV_SECTION_V1 = """
    Erstelle die Sektion "%s" für einen CV, tailored auf folgendes Projekt:

    Projekt: %s
    Geforderte Skills: %s
    Provider-Profil: %s

    Nutze NUR die folgenden belegten Skills und Erfahrungen:
    %s

    Die Sektion soll präzise und belegbar sein. Keine Übertreibungen.

    Antworte NUR mit dem Sektionstext, kein JSON, kein Markdown.
    """;

  public static final String CLASSIFY_FEEDBACK_V1 = """
    Analysiere das folgende Feedback zu einem verlorenen Projekt.
    Extrahiere strukturierte Informationen.

    Feedback:
    %s

    Antworte NUR als JSON:
    {
      "primaryReason": "missing_skill_depth|budget|timing|competitor|other",
      "missingSkills": ["string"],
      "overclaimedSkills": ["string"],
      "sentiment": "positive|neutral|negative",
      "actionableInsight": "string"
    }
    """;

  public static final String EXTRACT_SKILLS_V1 = """
    Extrahiere Skills aus dem folgenden Text. Ein Skill ist eine konkrete,
    belegbare Fähigkeit oder Kompetenz — kein Buzzword.

    Für jeden Skill bestimme:
    - name: normalisierter Skill-Name (z. B. "spring_boot", nicht "Spring Boot Framework")
    - category: TECHNICAL | DOMAIN | SOFT | TOOL | LANGUAGE | CERTIFICATION
    - strength: PRIMARY | STRONG | WORKING_KNOWLEDGE | ADJACENT
    - recency: CURRENT | RECENT | HISTORICAL
    - confidence: 0.0-1.0
    - evidence: konkreter Beleg aus dem Text (Zitat)

    WICHTIG:
    - Keine Skills erfinden die nicht im Text stehen.
    - Confidence < 0.5 wenn der Skill nur implizit erwähnt wird.

    Antworte NUR als JSON-Array:
    [{"name":"skill_slug","category":"TECHNICAL","strength":"PRIMARY","recency":"CURRENT","confidence":0.9,"evidence":"Zitat"}]

    Text:
    %s
    """;

  // ── DB-backed resolution ───────────────────────────────

  private static final Map<String, String> FALLBACKS = Map.of(
    "extract_requirements_v1",
    EXTRACT_REQUIREMENTS_V1,
    "extract_skills_v1",
    EXTRACT_SKILLS_V1,
    "generate_positioning_v1",
    GENERATE_POSITIONING_V1,
    "draft_cv_section_v1",
    DRAFT_CV_SECTION_V1,
    "classify_feedback_v1",
    CLASSIFY_FEEDBACK_V1
  );

  private final ConcurrentHashMap<String, String> templates =
    new ConcurrentHashMap<>(FALLBACKS);
  private final PromptTemplateRepository repository;

  public PromptRegistry(
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) PromptTemplateRepository repository
  ) {
    this.repository = repository;
    if (repository != null) {
      loadFromDb();
    } else {
      log.info("PromptRegistry: using hardcoded templates (no DB)");
    }
  }

  public synchronized void loadFromDb() {
    if (repository == null) return;
    try {
      int count = 0;
      for (var pt : repository.findAll()) {
        if (pt.getActive()) {
          templates.put(pt.getPromptKey(), pt.getTemplateText());
          count++;
        }
      }
      log.info("PromptRegistry: loaded {} templates from DB", count);
    } catch (Exception e) {
      log.warn("Failed to load prompts from DB: {}", e.getMessage());
    }
  }

  public String get(String key) {
    return templates.getOrDefault(
      key,
      FALLBACKS.getOrDefault(key, "Prompt not found: " + key)
    );
  }

  public String format(String key, Object... args) {
    return String.format(get(key), args);
  }
}
