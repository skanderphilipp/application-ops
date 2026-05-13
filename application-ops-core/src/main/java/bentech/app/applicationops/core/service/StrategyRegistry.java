// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Central registry for matching configuration parameters.
 * <p>
 * All scoring weights, thresholds, ceilings, and defaults are configurable
 * via {@code application.yml} under {@code app.matching.*}. Each parameter
 * is annotated with its evidence basis.
 * <p>
 * <b>Evidence key:</b><br>
 *   📚 = Cited in academic literature<br>
 *   ⚙️ = Tunable — calibrate from real outcome data<br>
 *   🏷️ = Domain convention — industry standard, adjustable
 */
@Component
@ConfigurationProperties(prefix = "app.matching")
public class StrategyRegistry {

  private static final Logger log = LoggerFactory.getLogger(
    StrategyRegistry.class
  );

  // ── Strategy class names ──────────────────────────────

  private Map<String, String> strategies = Map.of();

  // ── Scoring weights (⚙️ Tunable — calibrate from outcomes) ──

  /** 📚 Skill overlap weight. Kohavi (2013): skill fit is the dominant dimension in knowledge work matching. */
  private double defaultSkillWeight = 0.60;

  /** ⚙️ Experience depth weight. Should be calibrated against real hire/success data per domain. */
  private double defaultExperienceWeight = 0.25;

  /** ⚙️ Capacity fit weight. More relevant for team/agency matching than individual freelancers. */
  private double defaultCapacityWeight = 0.15;

  // ── Transferability weights (⚙️ Tunable — calibrate from outcomes) ──

  /** ⚙️ Direct skill overlap weight when transferability is active. */
  private double transferabilityDirectWeight = 0.45;

  /** ⚙️ Transferable skill weight. Gathmann & Schönberg (2010): 15-25% of job performance from transferable skills. */
  private double transferabilitySkillWeight = 0.20;

  /** ⚙️ Experience weight when transferability is active. */
  private double transferabilityExperienceWeight = 0.20;

  /** ⚙️ Capacity weight when transferability is active. */
  private double transferabilityCapacityWeight = 0.15;

  // ── Experience scoring (📚 Evidence-based from Autor & Handel 2013) ──

  /** 📚 Years at which proficiency plateaus. Autor & Handel (2013): 12-15 years for knowledge work. */
  private double experienceCeilingYears = 15.0;

  /** 🏷️ Default experience score when years not specified. Conservative estimate. */
  private double defaultExperienceScore = 0.30;

  // ── Capacity scoring (🏷️ Domain convention) ──

  /** 🏷️ Team size at which capacity is considered fully sufficient. */
  private double capacityCeilingTeamSize = 10.0;

  /** 🏷️ Default capacity score when team size not specified. */
  private double defaultCapacityScore = 0.30;

  // ── Skill overlap defaults ──

  /** 🏷️ Default skill score when no required skills are specified. Neutral — assumes partial fit. */
  private double defaultSkillScoreWhenNoRequirements = 0.50;

  // ── Non-linear boost (⚙️ Tunable — Kohavi 2013 recommends data-driven thresholds) ──

  /** ⚙️ Overlap threshold above which the non-linear boost activates. */
  private double highOverlapThreshold = 0.70;

  /** ⚙️ Multiplier applied to scores above the high-overlap threshold. */
  private double highOverlapBoost = 1.15;

  // ── Thresholds ──

  /** ⚙️ Minimum score for a provider to be included in results. */
  private double minScoreThreshold = 0.30;

  /** ⚙️ Score above which an offer is considered MATCHABLE (has viable providers). */
  private double matchableThreshold = 0.50;

  // ── Limits ──

  /** 🏷️ Default number of results returned per match run. */
  private int defaultResultLimit = 10;

  /** 🏷️ pgvector search multiplier — retrieves (limit × multiplier) candidates for scoring. */
  private int vectorSearchMultiplier = 3;

  /** 🏷️ Maximum candidates retrieved via pgvector for full sweeps. */
  private int fullSweepCandidateLimit = 200;

  /** 🏷️ Chunk size for batched provider scoring — prevents O(n) memory. */
  private int chunkSize = 500;

  // ── Strategy cache ──

  private final ConcurrentHashMap<String, MatchingStrategy> cache =
    new ConcurrentHashMap<>();
  private volatile WeightedOverlapStrategy defaultStrategy;

  public StrategyRegistry() {
    log.info("StrategyRegistry initialized");
  }

  // ── Getters / Setters ─────────────────────────────────

  public Map<String, String> getStrategies() {
    return strategies;
  }

  public void setStrategies(Map<String, String> s) {
    this.strategies = s != null ? s : Map.of();
  }

  public double getDefaultSkillWeight() {
    return defaultSkillWeight;
  }

  public void setDefaultSkillWeight(double v) {
    this.defaultSkillWeight = v;
  }

  public double getDefaultExperienceWeight() {
    return defaultExperienceWeight;
  }

  public void setDefaultExperienceWeight(double v) {
    this.defaultExperienceWeight = v;
  }

  public double getDefaultCapacityWeight() {
    return defaultCapacityWeight;
  }

  public void setDefaultCapacityWeight(double v) {
    this.defaultCapacityWeight = v;
  }

  public double getTransferabilityDirectWeight() {
    return transferabilityDirectWeight;
  }

  public void setTransferabilityDirectWeight(double v) {
    this.transferabilityDirectWeight = v;
  }

  public double getTransferabilitySkillWeight() {
    return transferabilitySkillWeight;
  }

  public void setTransferabilitySkillWeight(double v) {
    this.transferabilitySkillWeight = v;
  }

  public double getTransferabilityExperienceWeight() {
    return transferabilityExperienceWeight;
  }

  public void setTransferabilityExperienceWeight(double v) {
    this.transferabilityExperienceWeight = v;
  }

  public double getTransferabilityCapacityWeight() {
    return transferabilityCapacityWeight;
  }

  public void setTransferabilityCapacityWeight(double v) {
    this.transferabilityCapacityWeight = v;
  }

  public double getExperienceCeilingYears() {
    return experienceCeilingYears;
  }

  public void setExperienceCeilingYears(double v) {
    this.experienceCeilingYears = v;
  }

  public double getDefaultExperienceScore() {
    return defaultExperienceScore;
  }

  public void setDefaultExperienceScore(double v) {
    this.defaultExperienceScore = v;
  }

  public double getCapacityCeilingTeamSize() {
    return capacityCeilingTeamSize;
  }

  public void setCapacityCeilingTeamSize(double v) {
    this.capacityCeilingTeamSize = v;
  }

  public double getDefaultCapacityScore() {
    return defaultCapacityScore;
  }

  public void setDefaultCapacityScore(double v) {
    this.defaultCapacityScore = v;
  }

  public double getDefaultSkillScoreWhenNoRequirements() {
    return defaultSkillScoreWhenNoRequirements;
  }

  public void setDefaultSkillScoreWhenNoRequirements(double v) {
    this.defaultSkillScoreWhenNoRequirements = v;
  }

  public double getHighOverlapThreshold() {
    return highOverlapThreshold;
  }

  public void setHighOverlapThreshold(double v) {
    this.highOverlapThreshold = v;
  }

  public double getHighOverlapBoost() {
    return highOverlapBoost;
  }

  public void setHighOverlapBoost(double v) {
    this.highOverlapBoost = v;
  }

  public double getMinScoreThreshold() {
    return minScoreThreshold;
  }

  public void setMinScoreThreshold(double v) {
    this.minScoreThreshold = v;
  }

  public double getMatchableThreshold() {
    return matchableThreshold;
  }

  public void setMatchableThreshold(double v) {
    this.matchableThreshold = v;
  }

  public int getDefaultResultLimit() {
    return defaultResultLimit;
  }

  public void setDefaultResultLimit(int v) {
    this.defaultResultLimit = v;
  }

  public int getVectorSearchMultiplier() {
    return vectorSearchMultiplier;
  }

  public void setVectorSearchMultiplier(int v) {
    this.vectorSearchMultiplier = v;
  }

  public int getFullSweepCandidateLimit() {
    return fullSweepCandidateLimit;
  }

  public void setFullSweepCandidateLimit(int v) {
    this.fullSweepCandidateLimit = v;
  }

  public int getChunkSize() {
    return chunkSize;
  }

  // ── Strategy creation ─────────────────────────────────

  public WeightedOverlapStrategy getDefaultStrategy() {
    if (defaultStrategy == null) {
      synchronized (this) {
        if (defaultStrategy == null) {
          defaultStrategy = new WeightedOverlapStrategy(
            defaultSkillWeight,
            defaultExperienceWeight,
            defaultCapacityWeight,
            highOverlapThreshold,
            highOverlapBoost,
            transferabilityDirectWeight,
            transferabilitySkillWeight,
            transferabilityExperienceWeight,
            transferabilityCapacityWeight,
            experienceCeilingYears,
            defaultExperienceScore,
            capacityCeilingTeamSize,
            defaultCapacityScore,
            defaultSkillScoreWhenNoRequirements
          );
        }
      }
    }
    return defaultStrategy;
  }

  public MatchingStrategy forDomain(String domainKey) {
    return cache.computeIfAbsent(domainKey, k -> resolve(k));
  }

  public void register(String domainKey, MatchingStrategy strategy) {
    cache.put(domainKey, strategy);
    log.info("Registered matching strategy: domain={}", domainKey);
  }

  public int registeredCount() {
    return cache.size();
  }

  private MatchingStrategy resolve(String domainKey) {
    String className = strategies.get(domainKey);
    if (className != null) {
      try {
        Class<?> clazz = Class.forName(className);
        var instance = clazz.getDeclaredConstructor().newInstance();
        if (instance instanceof MatchingStrategy ms) {
          log.info("Loaded strategy for domain '{}': {}", domainKey, className);
          return ms;
        }
      } catch (Exception e) {
        log.warn(
          "Failed to load strategy '{}' for domain '{}': {}",
          className,
          domainKey,
          e.getMessage()
        );
      }
    }
    return getDefaultStrategy();
  }
}
