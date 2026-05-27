// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.SkillOntologyMapping;
import bentech.app.applicationops.core.domain.ProviderProfile;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Job-Market Skill-Overlap Strategie.
 * Bewertet Provider anhand der Skill-Überlappung mit Ontologie-Normalisierung.
 */
@Component
public class SkillOverlapStrategy implements MatchingStrategy {

  @Override
  public double calculateScore(
    ProviderProfile provider,
    List<String> requiredSkills
  ) {
    if (
      provider.getSkills() == null || provider.getSkills().isEmpty()
    ) return 0.0;

    var ontology = new SkillOntologyMapping(null);
    var providerSkills = provider
      .getSkills()
      .stream()
      .map(ontology::map)
      .map(String::toLowerCase)
      .toList();

    long matches = requiredSkills
      .stream()
      .filter(s -> MatchingService.containsExactToken(providerSkills, s))
      .count();

    double skillRatio = requiredSkills.isEmpty()
      ? 0.5
      : (double) matches / requiredSkills.size();
    double expBonus =
      provider.getYearsOfExperience() != null
        ? Math.min(provider.getYearsOfExperience() / 15.0, 1.0) * 0.2
        : 0.0;

    return Math.min(skillRatio * 0.8 + expBonus, 1.0);
  }
}
