// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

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
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Match Pipeline — encapsulates the multi-stage matching flow:
 * <ol>
 *   <li>pgvector candidate retrieval</li>
 *   <li>Skill normalization</li>
 *   <li>Per-provider scoring with normalized skills</li>
 *   <li>Result building</li>
 * </ol>
 *
 * <p>Extracted from {@link MatchingService} to separate pipeline orchestration
 * from service-level concerns (rationale generation, gap analysis, etc.).
 *
 */
@Component
public class MatchPipeline {

  private static final Logger log = LoggerFactory.getLogger(
    MatchPipeline.class
  );

  private final ProviderProfileRepository providerRepo;
  private final MatchRunRepository matchRunRepo;
  private final MatchResultRepository matchResultRepo;
  private final EmbeddingService embeddingService;
  private final StrategyRegistry strategyRegistry;
  private final SkillNormalizationService normalizationService;

  private final MatchingService matchingService;

  public MatchPipeline(
    ProviderProfileRepository providerRepo,
    MatchRunRepository matchRunRepo,
    MatchResultRepository matchResultRepo,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) EmbeddingService embeddingService,
    StrategyRegistry strategyRegistry,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) SkillNormalizationService normalizationService,
    @org.springframework.context.annotation.Lazy MatchingService matchingService
  ) {
    this.providerRepo = providerRepo;
    this.matchRunRepo = matchRunRepo;
    this.matchResultRepo = matchResultRepo;
    this.embeddingService = embeddingService;
    this.strategyRegistry = strategyRegistry;
    this.normalizationService = normalizationService;
    this.matchingService = matchingService;
  }

  /**
   * Executes the full matching pipeline against an offer's requirements.
   *
   * @param run                the MatchRun to update with stats
   * @param caseId             optional case context (null for offer-scoped)
   * @param offerId            optional offer context (null for case-scoped)
   * @param requirementSummary text summary for pgvector embedding
   * @param requiredSkills     list of required skill names
   * @param limit              max results to return (0 = use default)
   * @param skipRationale      if true, skips AI rationale generation
   * @return the updated MatchRun
   */
  public MatchRun execute(
    MatchRun run,
    UUID caseId,
    UUID offerId,
    String requirementSummary,
    List<String> requiredSkills,
    int limit,
    boolean skipRationale
  ) {
    // Stage 1: pgvector or linear scan
    List<ProviderProfile> candidates;
    if (embeddingService != null) {
      float[] emb = embeddingService.embed(requirementSummary);
      candidates = providerRepo.findSimilarByEmbedding(
        embeddingService.toPgVector(emb),
        Math.max(limit * strategyRegistry.getVectorSearchMultiplier(), 10)
      );
    } else {
      candidates = providerRepo.findAll();
    }

    var activeCandidates = candidates
      .stream()
      .filter(p -> p.getStatus() == ProfileStatus.ACTIVE)
      .toList();
    run.setTotalCandidates(activeCandidates.size());

    // Stage 2: Semantic skill normalization (LLM-cached) or fallback ontology
    List<String> normalizedRequired;
    List<String> normalizedProvider;
    Map<String, Map<String, Double>> transferabilityMap = Map.of();
    if (normalizationService != null) {
      var providerSkillsForNormalization = activeCandidates
        .stream()
        .flatMap(p ->
          p.getSkills() != null ? p.getSkills().stream() : Stream.empty()
        )
        .distinct()
        .toList();
      var normalization = normalizationService.normalizeForMatching(
        requiredSkills,
        providerSkillsForNormalization
      );
      normalizedRequired = normalization.normalizedRequired();
      normalizedProvider = normalization.normalizedProvider();
      transferabilityMap = normalization.transferabilityMap();
    } else {
      var ontology = new SkillOntologyMapping(null);
      normalizedRequired = requiredSkills
        .stream()
        .map(ontology::map)
        .distinct()
        .toList();
      normalizedProvider = List.of();
    }

    // Stage 3: Multi-Stage Scoring with chunked processing
    // Uses PriorityQueue to keep top-N results across chunks,
    // avoiding O(n) memory for all candidates at once.
    var strategy = strategyRegistry.forDomain("APPLICATION");
    double minScore = strategyRegistry.getMinScoreThreshold();
    int effectiveLimit =
      limit > 0 ? limit : strategyRegistry.getDefaultResultLimit();
    int chunkSize = strategyRegistry.getChunkSize();

    // Min-heap for top-N: smallest element at head, evicted when over limit
    PriorityQueue<MatchResult> topResults = new PriorityQueue<>(
      Comparator.comparingDouble(MatchResult::getOverallScore)
    );

    int totalScored = 0;
    for (
      int offset = 0;
      offset < activeCandidates.size();
      offset += chunkSize
    ) {
      int end = Math.min(offset + chunkSize, activeCandidates.size());
      var chunk = activeCandidates.subList(offset, end);

      for (var provider : chunk) {
        var normalizedProviderSkills = buildNormalizedProviderSkills(provider);
        double score = strategy.calculateScore(provider, normalizedRequired);

        if (
          strategy instanceof WeightedOverlapStrategy wos &&
          !normalizedProviderSkills.isEmpty()
        ) {
          double normalizedScore = wos.calculateScoreWithNormalization(
            provider,
            requiredSkills,
            normalizedProviderSkills
          );
          score = Math.max(score, normalizedScore);
        }

        if (
          strategy instanceof WeightedOverlapStrategy wos2 &&
          !transferabilityMap.isEmpty()
        ) {
          double transferabilityScore = wos2.calculateScoreWithTransferability(
            provider,
            normalizedRequired,
            transferabilityMap
          );
          score = Math.max(score, transferabilityScore);
        }

        if (score > minScore) {
          var result =
            matchingService != null && !skipRationale
              ? matchingService.buildResult(
                  run.getId(),
                  caseId,
                  offerId,
                  provider,
                  score,
                  normalizedRequired,
                  requiredSkills
                )
              : buildResultWithoutRationale(
                  run.getId(),
                  caseId,
                  offerId,
                  provider,
                  score,
                  normalizedRequired,
                  requiredSkills
                );

          topResults.offer(result);
          // Evict lowest if over limit
          if (topResults.size() > effectiveLimit) {
            topResults.poll();
          }
        }
        totalScored++;
      }
    }

    // Drain heap into sorted list (highest first)
    var sortedResults = new ArrayList<>(topResults);
    sortedResults.sort((a, b) ->
      Double.compare(b.getOverallScore(), a.getOverallScore())
    );
    matchResultRepo.saveAll(sortedResults);

    run.setReturnedResults(sortedResults.size());
    matchRunRepo.save(run);

    log.info(
      "Match complete: caseId={}, offerId={}, scored={}, results={}",
      caseId,
      offerId,
      totalScored,
      sortedResults.size()
    );
    return run;
  }

  /**
   * Builds the normalized skill set for a single provider using the
   * {@link SkillNormalizationService}. This is a cache-hit-only operation —
   * no LLM calls are made for pre-resolved skills.
   */
  private MatchResult buildResultWithoutRationale(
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
      .filter(s -> MatchingService.containsExactToken(pSkills, s))
      .toList();
    var gaps = normalizedRequired
      .stream()
      .filter(s -> matching.stream().noneMatch(m -> m.equalsIgnoreCase(s)))
      .toList();

    var highlights = new ArrayList<String>();
    if (p.getYearsOfExperience() != null && p.getYearsOfExperience() > 5) {
      highlights.add(p.getYearsOfExperience() + "+ Jahre Erfahrung");
    }
    if (p.getCertifications() != null && !p.getCertifications().isEmpty()) {
      highlights.add(p.getCertifications().size() + " Zertifizierungen");
    }
    if (p.getCompanyName() != null) {
      highlights.add("Firma: " + p.getCompanyName());
    }
    if (p.getIndustries() != null && !p.getIndustries().isEmpty()) {
      highlights.add("Branchen: " + String.join(", ", p.getIndustries()));
    }

    String name =
      p.getFullName() != null ? p.getFullName() : p.getCompanyName();
    String fallbackRationale = String.format(
      "Score: %.0f%%. Skills: %d/%d matched. Provider: %s. Key matches: %s.",
      score * 100,
      matching.size(),
      originalRequired.size(),
      name,
      String.join(", ", matching)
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
      .setHighlights(highlights)
      .setMatchRationale(fallbackRationale);
  }

  private List<String> buildNormalizedProviderSkills(ProviderProfile provider) {
    if (normalizationService == null || provider.getSkills() == null) {
      return List.of();
    }
    return normalizationService.normalizeProviderSkills(provider);
  }
}
