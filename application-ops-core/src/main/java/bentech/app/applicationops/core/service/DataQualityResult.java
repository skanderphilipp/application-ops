// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import java.util.List;

/**
 * Standardized data quality gap structure.
 * Used by DataQualityService and exposed via API/MCP.
 *
 * References: Pipino et al. (2002), Batini et al. (2009)
 */
public record DataQualityResult(
    boolean isComplete,
    int score,
    List<Gap> gaps,
    List<String> suggestions
) {
  public static DataQualityResult complete() {
    return new DataQualityResult(true, 100, List.of(), List.of());
  }

  public record Gap(
      String field,
      String severity,
      String description,
      String suggestion
  ) {}
}
