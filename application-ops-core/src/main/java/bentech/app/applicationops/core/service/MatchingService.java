// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.AiClient;
import bentech.app.applicationops.core.ai.EmbeddingService;
import bentech.app.applicationops.core.ai.SkillNormalizationService;
import bentech.app.applicationops.core.ai.SkillOntologyMapping;
import bentech.app.applicationops.core.domain.MatchResult;
import bentech.app.applicationops.core.domain.MatchRun;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.repository.MatchResultRepository;
import bentech.app.applicationops.core.repository.MatchRunRepository;
import bentech.app.applicationops.core.repository.ProviderProfileRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Multi-Stage Matching Engine.
 *
 * <p>Pipeline:
 * <ol>
 *   <li>Requirement-Embedding via {@link EmbeddingService}</li>
 *   <li>pgvector Cosine Similarity Search (statt linearem Scan)</li>
 *   <li>Skill-Overlap Scoring mit Ontologie-Normalisierung via
 *       {@link StrategyRegistry}</li>
 *   <li>Experience + Capacity Scoring</li>
 *   <li>AI-generierte Match-Rationale via {@link AiClient}</li>
 * </ol>
 *
 * <p>Match ist ein SPEKTRUM (0.0-1.0), kein Boolean.
 * Scores sind Orientierung — die finale Entscheidung trifft der Human Review.
 *
 */
@Service
@Transactional
public class MatchingService {

  private static final Logger log = LoggerFactory.getLogger(
    MatchingService.class
  );
  private final MatchPipeline matchPipeline;
  private final ProviderProfileRepository providerRepo;
  private final MatchRunRepository matchRunRepo;
  private final MatchResultRepository matchResultRepo;
  private final EmbeddingService embeddingService;
  private final StrategyRegistry strategyRegistry;
  private final AiClient llmClient;
  private final SkillNormalizationService normalizationService;

  private static final String GENERATE_RATIONALE_PROMPT = """
    Erstelle eine präzise Begründung (1-2 Sätze), warum dieser Provider
    zum Projekt passt — basierend auf den tatsächlichen Belegen.

    Projekt-Skills: %s
    Provider: %s (Typ: %s)
    Provider-Skills: %s
    Matching-Skills: %s
    Fehlende Skills: %s
    Erfahrung: %d Jahre
    Team-Größe: %d
    Score: %.0f%%

    Fokussiere auf konkrete Skill-Matches und Erfahrung.
    Keine generischen Floskeln. Nicht übertreiben.

    Antworte NUR mit der Begründung (1-2 Sätze), kein JSON.
    """;

  public MatchingService(
    MatchPipeline matchPipeline,
    ProviderProfileRepository providerRepo,
    MatchRunRepository matchRunRepo,
    MatchResultRepository matchResultRepo,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) EmbeddingService embeddingService,
    StrategyRegistry strategyRegistry,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) AiClient llmClient,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) SkillNormalizationService normalizationService
  ) {
    this.matchPipeline = matchPipeline;
    this.providerRepo = providerRepo;
    this.matchRunRepo = matchRunRepo;
    this.matchResultRepo = matchResultRepo;
    this.embeddingService = embeddingService;
    this.strategyRegistry = strategyRegistry;
    this.llmClient = llmClient;
    this.normalizationService = normalizationService;
  }

  /**
   * Case-scoped matching — runs matching for an existing Case.
   * Delegates to the shared pipeline with caseId context.
   */
  public MatchRun match(
    UUID caseId,
    String requirementSummary,
    List<String> requiredSkills,
    int limit
  ) {
    log.info(
      "Starting case match: caseId={}, requiredSkills={}",
      caseId,
      requiredSkills
    );

    var run = new MatchRun()
      .setCaseId(caseId)
      .setRunVersion("2.0")
      .setModel("pgvector-cosine+ontology");
    run = matchRunRepo.save(run);

    return matchPipeline.execute(
      run,
      caseId,
      null,
      requirementSummary,
      requiredSkills,
      limit,
      false
    );
  }

  /**
   * Offer-scoped matching — runs matching against a ProjectOffer
   * WITHOUT requiring a Case. Stores scores in MatchResult
   * independent of any Case. A Case is only created later
   * for promising matches.
   *
   * <p>This enables the Match-First Architecture:
   * Offer → Match → Score → (promising?) → Create Case.
   */
  public MatchRun matchOffer(
    UUID offerId,
    String requirementSummary,
    List<String> requiredSkills,
    int limit
  ) {
    log.info(
      "Starting offer match: offerId={}, requiredSkills={}",
      offerId,
      requiredSkills
    );

    var run = new MatchRun()
      .setProjectOfferId(offerId)
      .setRunVersion("2.0")
      .setModel("pgvector-cosine+ontology");
    run = matchRunRepo.save(run);

    return matchPipeline.execute(
      run,
      null,
      offerId,
      requirementSummary,
      requiredSkills,
      limit,
      false
    );
  }

  /**
   * Full-sweep matching — matches an offer against ALL active providers.
   * Used for nightly batch sweeps where completeness matters more than speed.
   * Embeds are cached; scoring is pure computation (no AI).
   * Skips match rationale generation to avoid unnecessary LLM costs.
   */
  public MatchRun matchOfferFullSweep(
    UUID offerId,
    String requirementSummary,
    List<String> requiredSkills,
    int maxResults
  ) {
    log.debug("Starting full-sweep match: offerId={}", offerId);

    var run = new MatchRun()
      .setProjectOfferId(offerId)
      .setRunVersion("2.0-full-sweep")
      .setModel("pgvector-cosine-full");
    run = matchRunRepo.save(run);

    return matchPipeline.execute(
      run,
      null,
      offerId,
      requirementSummary,
      requiredSkills,
      maxResults,
      true // skip rationale for batch sweeps
    );
  }

  // Package-private: called by MatchPipeline
  MatchResult buildResult(
    UUID runId,
    UUID caseId,
    UUID offerId,
    ProviderProfile p,
    double score,
    List<String> normalizedRequired,
    List<String> originalRequired
  ) {
    var ontology = new SkillOntologyMapping(null);
    var pSkills =
      p.getSkills() != null
        ? p
            .getSkills()
            .stream()
            .map(ontology::map)
            .map(String::toLowerCase)
            .toList()
        : List.<String>of();

    var matching = normalizedRequired
      .stream()
      .filter(s -> containsExactToken(pSkills, s))
      .toList();
    var gaps = normalizedRequired
      .stream()
      .filter(s -> matching.stream().noneMatch(m -> m.equalsIgnoreCase(s)))
      .toList();

    // AI-generated match rationale
    String rationale = generateRationale(
      p,
      originalRequired,
      matching,
      gaps,
      score
    );

    return new MatchResult()
      .setMatchRunId(runId)
      .setCaseId(caseId)
      .setProjectOfferId(offerId)
      .setProviderProfileId(p.getId())
      .setProviderUpdatedAt(p.getUpdatedAt())
      .setOverallScore(score)
      .setRequirementScore(
        normalizedRequired.isEmpty()
          ? 0.5
          : (double) matching.size() / normalizedRequired.size()
      )
      .setExperienceScore(
        p.getYearsOfExperience() != null
          ? Math.min(p.getYearsOfExperience() / 15.0, 1.0)
          : 0.5
      )
      .setCapacityScore(
        p.getTeamSize() != null ? Math.min(p.getTeamSize() / 10.0, 1.0) : 0.5
      )
      .setMatchingPoints(matching)
      .setGaps(gaps)
      .setHighlights(buildHighlights(p))
      .setMatchRationale(rationale);
  }

  /**
   * Builds a MatchResult without AI rationale — for batch sweeps.
   * Package-private: called by MatchPipeline.
   */
  MatchResult buildResultSweep(
    UUID runId,
    UUID caseId,
    UUID offerId,
    ProviderProfile p,
    double score,
    List<String> normalizedRequired,
    List<String> originalRequired
  ) {
    var ontology = new SkillOntologyMapping(null);
    var pSkills =
      p.getSkills() != null
        ? p
            .getSkills()
            .stream()
            .map(ontology::map)
            .map(String::toLowerCase)
            .toList()
        : List.<String>of();

    var matching = normalizedRequired
      .stream()
      .filter(s -> containsExactToken(pSkills, s))
      .toList();
    var gaps = normalizedRequired
      .stream()
      .filter(s -> matching.stream().noneMatch(m -> m.equalsIgnoreCase(s)))
      .toList();

    return new MatchResult()
      .setMatchRunId(runId)
      .setCaseId(caseId)
      .setProjectOfferId(offerId)
      .setProviderProfileId(p.getId())
      .setProviderUpdatedAt(p.getUpdatedAt())
      .setOverallScore(score)
      .setRequirementScore(
        normalizedRequired.isEmpty()
          ? 0.5
          : (double) matching.size() / normalizedRequired.size()
      )
      .setExperienceScore(
        p.getYearsOfExperience() != null
          ? Math.min(p.getYearsOfExperience() / 15.0, 1.0)
          : 0.5
      )
      .setCapacityScore(
        p.getTeamSize() != null ? Math.min(p.getTeamSize() / 10.0, 1.0) : 0.5
      )
      .setMatchingPoints(matching)
      .setGaps(gaps)
      .setHighlights(buildHighlights(p))
      .setMatchRationale(
        buildFallbackRationale(p, matching, originalRequired, score)
      );
  }

  private String generateRationale(
    ProviderProfile p,
    List<String> requiredSkills,
    List<String> matchingSkills,
    List<String> gaps,
    double score
  ) {
    if (llmClient == null) {
      return buildFallbackRationale(p, matchingSkills, requiredSkills, score);
    }

    try {
      String providerName =
        p.getFullName() != null ? p.getFullName() : p.getCompanyName();
      String prompt = GENERATE_RATIONALE_PROMPT.formatted(
        String.join(", ", requiredSkills),
        providerName,
        p.getType().name(),
        String.join(", ", p.getSkills() != null ? p.getSkills() : List.of()),
        String.join(", ", matchingSkills),
        String.join(", ", gaps),
        p.getYearsOfExperience() != null ? p.getYearsOfExperience() : 0,
        p.getTeamSize() != null ? p.getTeamSize() : 0,
        score * 100
      );
      String rationale = llmClient
        .complete("generate_match_rationale_v1", prompt)
        .trim();
      if (!rationale.isBlank()) {
        log.debug(
          "AI rationale generated for provider {}: {}...",
          p.getId(),
          rationale.substring(0, Math.min(80, rationale.length()))
        );
        return rationale;
      }
    } catch (Exception e) {
      log.warn(
        "Failed to generate AI match rationale for provider {}: {}",
        p.getId(),
        e.getMessage()
      );
    }
    return buildFallbackRationale(p, matchingSkills, requiredSkills, score);
  }

  private String buildFallbackRationale(
    ProviderProfile p,
    List<String> matchingSkills,
    List<String> requiredSkills,
    double score
  ) {
    String name =
      p.getFullName() != null ? p.getFullName() : p.getCompanyName();
    return String.format(
      "Score: %.0f%%. Skills: %d/%d matched. Provider: %s. Key matches: %s.",
      score * 100,
      matchingSkills.size(),
      requiredSkills.size(),
      name,
      String.join(", ", matchingSkills)
    );
  }

  /**
   * Checks whether {@code skillList} contains {@code token} as an exact
   * normalized token.  A skill "java" will NOT match "javascript".
   * Skills are split on underscores and compared case-insensitively.
   */
  static boolean containsExactToken(List<String> skillList, String token) {
    var tokenSet = tokenize(token);
    for (var s : skillList) {
      if (!java.util.Collections.disjoint(tokenize(s), tokenSet)) {
        return true;
      }
    }
    return false;
  }

  private static Set<String> tokenize(String s) {
    var tokens = new HashSet<String>();
    for (var t : s.toLowerCase().split("[_\\s-]+")) {
      if (!t.isBlank()) tokens.add(t);
    }
    return tokens;
  }

  private List<String> buildHighlights(ProviderProfile p) {
    var h = new ArrayList<String>();
    if (p.getYearsOfExperience() != null && p.getYearsOfExperience() > 5) h.add(
      p.getYearsOfExperience() + "+ Jahre Erfahrung"
    );
    if (
      p.getCertifications() != null && !p.getCertifications().isEmpty()
    ) h.add(p.getCertifications().size() + " Zertifizierungen");
    if (p.getCompanyName() != null) h.add("Firma: " + p.getCompanyName());
    if (p.getIndustries() != null && !p.getIndustries().isEmpty()) h.add(
      "Branchen: " + String.join(", ", p.getIndustries())
    );
    return h;
  }

  /**
   * Finds all MatchResults for a specific provider across all offers.
   * Enables the "provider's perspective": "which offers match me?"
   */
  @Transactional(readOnly = true)
  public List<MatchResult> findMatchesForProvider(
    UUID providerId,
    double minScore
  ) {
    return matchResultRepo.findByProviderProfileIdAndOverallScoreGreaterThanEqual(
      providerId,
      minScore
    );
  }

  /**
   * Aggregates skill gaps for a provider across all offers they partially match.
   * Returns skills sorted by how often they appear as gaps — the "what to learn" list.
   */
  @Transactional(readOnly = true)
  public List<SkillGapSummary> analyzeSkillGaps(
    UUID providerId,
    double minScore
  ) {
    var results = findMatchesForProvider(providerId, minScore);
    var gapCounts = new java.util.LinkedHashMap<String, SkillGapSummary>();

    for (var r : results) {
      if (r.getGaps() == null) continue;
      for (var gap : r.getGaps()) {
        gapCounts
          .computeIfAbsent(gap, k -> new SkillGapSummary(k))
          .record(r.getOverallScore(), r.getProjectOfferId());
      }
    }

    return gapCounts
      .values()
      .stream()
      .sorted((a, b) -> Integer.compare(b.getCount(), a.getCount()))
      .toList();
  }

  /**
   * Summary of a skill gap — how often it appears and across which offers.
   * Mutable helper used during aggregation.
   */
  public static class SkillGapSummary {

    private final String skill;
    private int count;
    private double totalScore;
    private final List<UUID> offerIds = new ArrayList<>();

    public SkillGapSummary(String skill) {
      this.skill = skill;
    }

    void record(double score, UUID offerId) {
      count++;
      totalScore += score;
      if (offerId != null) offerIds.add(offerId);
    }

    public String getSkill() {
      return skill;
    }

    public int getCount() {
      return count;
    }

    public double getAvgScoreWhenMissing() {
      return count > 0 ? totalScore / count : 0;
    }

    public List<UUID> getOfferIds() {
      return offerIds;
    }
  }
}
