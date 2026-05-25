// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.FeedbackItem;
import java.util.List;
import java.util.Map;

/**
 * Analyzes feedback to produce insights — swappable implementation.
 * Strategy pattern: different implementations for different analysis needs.
 *
 * MANDATORY CONSTRAINT (Sculley 2014, Munro 2020):
 *   Insights are SUGGESTIONS for human review. Never auto-apply.
 *   No model retraining. No auto-ranking updates. No skill re-scoring.
 *
 */
public interface FeedbackAnalyzer {

  /** Analyze a single feedback item, returning human-readable insights. */
  List<String> analyze(FeedbackItem feedback);

  /** Batch analyze all feedback for aggregate insights. */
  Map<String, Object> aggregate();

  /** Type identifier for strategy selection. */
  String type();
}
