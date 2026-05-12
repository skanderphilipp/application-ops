// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.SkillConcept;
import bentech.app.applicationops.core.repository.SkillConceptRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * LLM-based skill normalization service.
 *
 * <p>Normalizes a raw skill name into its concept family:
 * canonical concept, aliases, related skills, and transferable equivalents.
 * Results are cached in PostgreSQL — LLM is called once per unique skill.
 *
 * <p>Replaces the manual 18-entry alias table in {@link SkillOntologyMapping}
 * with an LLM-powered, self-improving ontology.
 *
 */
@Component
public class SkillNormalizationService {

  private static final Logger log = LoggerFactory.getLogger(
    SkillNormalizationService.class
  );

  private final SkillConceptRepository repo;
  private final AiClient aiClient;
  private final SkillOntologyMapping fallbackOntology;
  private final ObjectMapper mapper = new ObjectMapper();

  private static final String RESOLVE_SKILL_PROMPT = """
    You are a technical skill taxonomy expert. Normalize the given skill \
    into its concept family.

    Skill to normalize: %s

    Return a JSON object with:
    {
      "canonical_concept": "the broader concept this skill belongs to \
    (e.g. 'container_orchestration' for 'kubernetes')",
      "aliases": ["common abbreviations", "alternative spellings"],
      "related_skills": ["closely related skills in the same family"],
      "transferable_to": ["equivalent skills on different platforms/vendors"],
      "transferability_scores": [0.0-1.0 scores parallel to transferable_to \
    array]
    }

    Rules:
    - Use snake_case for all skill names
    - Do NOT normalize across fundamentally different domains \
    (Java is NOT related to JavaScript)
    - Transferability means: a person with skill A could do skill B \
    with minimal ramp-up
    - Vendor variants (AWS S3 → GCP Cloud Storage) should have \
    transferability 0.85-0.95
    - Tool family variants (Snowflake → BigQuery) should have \
    transferability 0.60-0.75
    - Unrelated skills should have transferability 0.0

    Respond ONLY with valid JSON. No markdown, no explanation.
    """;

  public SkillNormalizationService(
    SkillConceptRepository repo,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) AiClient aiClient,
    SkillOntologyMapping fallbackOntology
  ) {
    this.repo = repo;
    this.aiClient = aiClient;
    this.fallbackOntology = fallbackOntology;
    log.info("SkillNormalizationService ready");
  }

  /**
   * Resolves a skill into its concept family.
   * First checks cache, then falls back to LLM.
   */
  public SkillConcept resolve(String rawSkill) {
    String normalized = normalize(rawSkill);

    // Check cache
    var cached = repo.findBySkillNameIgnoreCase(normalized);
    if (cached.isPresent()) {
      var concept = cached.get();
      concept.markUsed();
      repo.save(concept);
      log.debug(
        "Skill concept cache hit: {} → {}",
        rawSkill,
        concept.getCanonicalConcept()
      );
      return concept;
    }

    // Resolve via LLM
    return resolveViaLlm(rawSkill, normalized);
  }

  /**
   * Batch normalizes all skills from both offers and providers.
   * Returns normalized sets for matching.
   */
  public NormalizationResult normalizeForMatching(
    List<String> requiredSkills,
    List<String> providerSkills
  ) {
    var normalizedRequired = new HashSet<String>();
    var normalizedProvider = new HashSet<String>();
    var transferabilityMap = new HashMap<String, Map<String, Double>>();

    // Normalize all required skills
    for (var skill : requiredSkills) {
      if (skill == null || skill.isBlank()) continue;
      var concept = resolve(skill);
      normalizedRequired.add(concept.getCanonicalConcept());
      if (concept.getAliases() != null) normalizedRequired.addAll(concept.getAliases());
      if (concept.getRelatedSkills() != null) normalizedRequired.addAll(
        concept.getRelatedSkills()
      );

      // Store transferability for scoring
      if (
        concept.getTransferableTo() != null &&
        concept.getTransferabilityScores() != null
      ) {
        for (
          int i = 0;
          i <
          Math.min(
            concept.getTransferableTo().size(),
            concept.getTransferabilityScores().size()
          );
          i++
        ) {
          transferabilityMap
            .computeIfAbsent(concept.getCanonicalConcept(), k -> new HashMap<>())
            .put(
              concept.getTransferableTo().get(i),
              concept.getTransferabilityScores().get(i)
            );
        }
      }
    }

    // Normalize all provider skills
    for (var skill : providerSkills) {
      if (skill == null || skill.isBlank()) continue;
      var concept = resolve(skill);
      normalizedProvider.add(concept.getCanonicalConcept());
      if (concept.getAliases() != null) normalizedProvider.addAll(concept.getAliases());
      if (concept.getRelatedSkills() != null) normalizedProvider.addAll(
        concept.getRelatedSkills()
      );
    }

    log.debug(
      "Normalized: {} required → {} concepts, {} provider → {} concepts",
      requiredSkills.size(),
      normalizedRequired.size(),
      providerSkills.size(),
      normalizedProvider.size()
    );

    return new NormalizationResult(
      new ArrayList<>(normalizedRequired),
      new ArrayList<>(normalizedProvider),
      transferabilityMap
    );
  }

  /**
   * Normalizes a provider's skill set by resolving each skill through the concept cache.
   * Returns all canonical concepts, aliases, and related skills for matching.
   * This is a cache-hit-only operation — no LLM calls are made for pre-resolved skills.
   */
  public List<String> normalizeProviderSkills(ProviderProfile provider) {
    if (provider.getSkills() == null) return List.of();
    var normalized = new ArrayList<String>();
    for (var skill : provider.getSkills()) {
      if (skill == null || skill.isBlank()) continue;
      var concept = resolve(skill);
      normalized.add(concept.getCanonicalConcept());
      normalized.add(skill.toLowerCase());
      if (concept.getAliases() != null) normalized.addAll(concept.getAliases());
      if (concept.getRelatedSkills() != null) normalized.addAll(concept.getRelatedSkills());
    }
    return normalized;
  }

  public record NormalizationResult(
    List<String> normalizedRequired,
    List<String> normalizedProvider,
    Map<String, Map<String, Double>> transferabilityMap
  ) {}

  // Internal

  private SkillConcept resolveViaLlm(String rawSkill, String normalized) {
    if (aiClient == null) {
      log.debug(
        "No AiClient available, using fallback ontology for: {}",
        rawSkill
      );
      return buildFallback(rawSkill, normalized);
    }

    try {
      String prompt = RESOLVE_SKILL_PROMPT.formatted(rawSkill);
      String response = aiClient.complete("normalize_skill_v1", prompt);
      String cleaned = cleanJson(response);

      var node = mapper.readTree(cleaned);

      var concept = new SkillConcept()
        .setSkillName(normalized)
        .setCanonicalConcept(node.path("canonical_concept").asText(normalized))
        .setSource("LLM")
        .setUsageCount(1)
        .setLastUsedAt(Instant.now());

      // Aliases
      var aliasNode = node.path("aliases");
      if (aliasNode.isArray()) {
        var aliases = new ArrayList<String>();
        aliasNode.forEach(a -> aliases.add(a.asText().toLowerCase()));
        concept.setAliases(aliases);
      }

      // Related skills
      var relatedNode = node.path("related_skills");
      if (relatedNode.isArray()) {
        var related = new ArrayList<String>();
        relatedNode.forEach(r -> related.add(r.asText().toLowerCase()));
        concept.setRelatedSkills(related);
      }

      // Transferable
      var transferNode = node.path("transferable_to");
      var scoreNode = node.path("transferability_scores");
      if (transferNode.isArray() && scoreNode.isArray()) {
        var transferable = new ArrayList<String>();
        var scores = new ArrayList<Double>();
        for (
          int i = 0;
          i < Math.min(transferNode.size(), scoreNode.size());
          i++
        ) {
          transferable.add(transferNode.get(i).asText().toLowerCase());
          scores.add(scoreNode.get(i).asDouble());
        }
        concept.setTransferableTo(transferable);
        concept.setTransferabilityScores(scores);
      }

      repo.save(concept);
      log.info(
        "Skill normalized via LLM: {} → {} ({} related, {} transferable)",
        rawSkill,
        concept.getCanonicalConcept(),
        concept.getRelatedSkills() != null
          ? concept.getRelatedSkills().size()
          : 0,
        concept.getTransferableTo() != null
          ? concept.getTransferableTo().size()
          : 0
      );

      return concept;
    } catch (Exception e) {
      log.warn("LLM normalization failed for '{}': {}", rawSkill, e.getMessage());
      return buildFallback(rawSkill, normalized);
    }
  }

  private SkillConcept buildFallback(String rawSkill, String normalized) {
    // Use the old ontology mapping for the canonical concept
    String concept = fallbackOntology.map(rawSkill);

    return new SkillConcept()
      .setSkillName(normalized)
      .setCanonicalConcept(concept)
      .setSource("FALLBACK")
      .setUsageCount(1)
      .setLastUsedAt(Instant.now());
  }

  private String normalize(String skill) {
    return skill
      .toLowerCase()
      .trim()
      .replaceAll("[^a-z0-9]+", "_")
      .replaceAll("_+", "_");
  }

  private String cleanJson(String response) {
    String cleaned = response.trim();
    if (cleaned.startsWith("```json")) cleaned = cleaned.substring(7);
    if (cleaned.startsWith("```")) cleaned = cleaned.substring(3);
    if (cleaned.endsWith("```")) cleaned = cleaned.substring(
      0,
      cleaned.length() - 3
    );
    return cleaned.trim();
  }
}
