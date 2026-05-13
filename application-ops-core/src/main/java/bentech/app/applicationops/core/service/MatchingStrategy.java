// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.ProviderProfile;
import java.util.List;

/**
 * Matching-Strategie — austauschbar je nach Domain.
 *
 * <p>Implementations are loaded and managed by {@link StrategyRegistry},
 * which supports DB or configuration-based strategy selection per domain
 * key (e.g. "APPLICATION", "PROPOSAL"). The default implementation is
 * {@link WeightedOverlapStrategy}, which balances skill overlap (60%),
 * experience depth (25%), and capacity fit (15%).
 *
 */
@FunctionalInterface
public interface MatchingStrategy {
  /**
   * Calculates a match score between a provider and required skills.
   *
   * @param provider       the provider profile to evaluate
   * @param requiredSkills the normalized list of required skill concepts
   * @return a score between 0.0 (no match) and 1.0 (perfect match)
   */
  double calculateScore(ProviderProfile provider, List<String> requiredSkills);
}
