// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.SkillOntologyMapping;
import bentech.app.applicationops.core.domain.ProviderProfile;
import java.util.List;
import java.util.Map;

/**
 * Weighted multi-dimensional matching strategy.
 * <p>
 * All parameters are configurable via {@link StrategyRegistry} and
 * {@code application.yml} under {@code app.matching.*}.
 * <p>
 * <b>Scoring formula (standard):</b><br>
 *   score = w₁×skillOverlap + w₂×experience + w₃×capacity<br>
 *   if skillOverlap > threshold: score = score × boost<br>
 *   clamp to [0, 1]
 * <p>
 * <b>Experience:</b> min(years / ceiling, 1.0), default 0.30<br>
 * <b>Capacity:</b> min(teamSize / ceiling, 1.0), default 0.30<br>
 * <b>Skill overlap:</b> Jaccard similarity with ontology normalization
 */
public class WeightedOverlapStrategy implements MatchingStrategy {

  private final double skillWeight, experienceWeight, capacityWeight;
  private final double highOverlapThreshold, highOverlapBoost;
  private final double transferDirectW, transferSkillW, transferExpW, transferCapW;
  private final double expCeiling, defaultExp;
  private final double capCeiling, defaultCap;
  private final double defaultSkillWhenNoReqs;

  public WeightedOverlapStrategy(
    double skillWeight,
    double experienceWeight,
    double capacityWeight,
    double highOverlapThreshold,
    double highOverlapBoost,
    double transferDirectW,
    double transferSkillW,
    double transferExpW,
    double transferCapW,
    double expCeiling,
    double defaultExp,
    double capCeiling,
    double defaultCap,
    double defaultSkillWhenNoReqs
  ) {
    this.skillWeight = skillWeight;
    this.experienceWeight = experienceWeight;
    this.capacityWeight = capacityWeight;
    this.highOverlapThreshold = highOverlapThreshold;
    this.highOverlapBoost = highOverlapBoost;
    this.transferDirectW = transferDirectW;
    this.transferSkillW = transferSkillW;
    this.transferExpW = transferExpW;
    this.transferCapW = transferCapW;
    this.expCeiling = expCeiling;
    this.defaultExp = defaultExp;
    this.capCeiling = capCeiling;
    this.defaultCap = defaultCap;
    this.defaultSkillWhenNoReqs = defaultSkillWhenNoReqs;
  }

  @Override
  public double calculateScore(ProviderProfile p, List<String> requiredSkills) {
    double ss = calculateSkillOverlap(p, requiredSkills, null);
    return finalScore(
      ss,
      expScore(p),
      capScore(p),
      skillWeight,
      experienceWeight,
      capacityWeight
    );
  }

  public double calculateScoreWithNormalization(
    ProviderProfile p,
    List<String> requiredSkills,
    List<String> normalizedProvider
  ) {
    double ss = calculateSkillOverlap(p, requiredSkills, normalizedProvider);
    return finalScore(
      ss,
      expScore(p),
      capScore(p),
      skillWeight,
      experienceWeight,
      capacityWeight
    );
  }

  public double calculateScoreWithTransferability(
    ProviderProfile p,
    List<String> required,
    Map<String, Map<String, Double>> map
  ) {
    double dss = calculateSkillOverlap(p, required, null);
    double tss = calculateTransferOverlap(p, required, map);
    return finalScore(
      dss + tss,
      expScore(p),
      capScore(p),
      transferDirectW + transferSkillW,
      transferExpW,
      transferCapW
    );
  }

  private double finalScore(
    double ss,
    double es,
    double cs,
    double sw,
    double ew,
    double cw
  ) {
    double score = (ss * sw) + (es * ew) + (cs * cw);
    if (ss > highOverlapThreshold) score = Math.min(
      1.0,
      score * highOverlapBoost
    );
    return Math.clamp(score, 0.0, 1.0);
  }

  private double expScore(ProviderProfile p) {
    return p.getYearsOfExperience() != null
      ? Math.min(p.getYearsOfExperience() / expCeiling, 1.0)
      : defaultExp;
  }

  private double capScore(ProviderProfile p) {
    return p.getTeamSize() != null
      ? Math.min(p.getTeamSize() / capCeiling, 1.0)
      : defaultCap;
  }

  double calculateSkillOverlap(
    ProviderProfile p,
    List<String> required,
    List<String> normalizedProvider
  ) {
    if (required == null || required.isEmpty()) return defaultSkillWhenNoReqs;
    var ps = p.getSkills();
    if (ps == null || ps.isEmpty()) return 0.0;
    var np = (normalizedProvider != null && !normalizedProvider.isEmpty())
      ? normalizedProvider.stream().map(String::toLowerCase).toList()
      : ps
          .stream()
          .map(s -> new SkillOntologyMapping(null).map(s))
          .map(String::toLowerCase)
          .toList();
    var nr = required
      .stream()
      .map(s -> new SkillOntologyMapping(null).map(s))
      .map(String::toLowerCase)
      .toList();
    long m = nr
      .stream()
      .filter(r -> MatchingService.containsExactToken(np, r))
      .count();
    return (double) m / nr.size();
  }

  private double calculateTransferOverlap(
    ProviderProfile p,
    List<String> required,
    Map<String, Map<String, Double>> map
  ) {
    if (required == null || required.isEmpty()) return 0.0;
    var ps = p.getSkills();
    if (ps == null || ps.isEmpty()) return 0.0;
    var np = ps.stream().map(String::toLowerCase).toList();
    double total = 0.0;
    int scored = 0;
    for (var r : required) {
      var transfers = map.get(r);
      if (transfers == null) continue;
      double best = 0.0;
      for (var e : transfers.entrySet()) {
        if (np.contains(e.getKey().toLowerCase())) best = Math.max(
          best,
          e.getValue()
        );
      }
      total += best;
      scored++;
    }
    return scored > 0 ? total / scored : 0.0;
  }
}
