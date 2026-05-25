// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.FeedbackInsight;
import bentech.app.applicationops.core.domain.FeedbackItem;
import bentech.app.applicationops.core.repository.FeedbackInsightRepository;
import bentech.app.applicationops.core.repository.FeedbackItemRepository;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default feedback analyzer — gap tracking, overclaim detection, trend analysis.
 *
 * Human-in-the-Loop Gate (Munro 2020):
 *   All insights are SUGGESTIONS. Zero automatic actions on matching/provider data.
 *
 */
@Service
@Transactional
public class FeedbackService implements FeedbackAnalyzer {

  private static final Logger log = LoggerFactory.getLogger(
    FeedbackService.class
  );
  private final FeedbackItemRepository feedbackRepo;
  private final FeedbackInsightRepository insightRepo;

  public FeedbackService(
    FeedbackItemRepository feedbackRepo,
    FeedbackInsightRepository insightRepo
  ) {
    this.feedbackRepo = feedbackRepo;
    this.insightRepo = insightRepo;
  }

  /** Store feedback and compute insights. */
  public FeedbackItem store(FeedbackItem feedback) {
    var saved = feedbackRepo.save(feedback);
    log.info(
      "Feedback stored: caseId={}, outcome={}, reason={}",
      feedback.getCaseId(),
      feedback.getOutcome(),
      feedback.getPrimaryReason()
    );
    computeInsights(saved);
    return saved;
  }

  @Override
  public List<String> analyze(FeedbackItem f) {
    var insights = new ArrayList<String>();

    // Skill gaps
    if (f.getMissingSkills() != null) {
      for (var skill : f.getMissingSkills()) {
        var count = upsertInsight("SKILL_GAP", skill, f.getCreatedAt());
        insights.add(
          "Skill '" + skill + "' flagged as gap (" + count + " occurrences)"
        );
      }
    }

    // Overclaimed skills
    if (f.getOverclaimedSkills() != null) {
      for (var skill : f.getOverclaimedSkills()) {
        var count = upsertInsight("OVERCLAIM", skill, f.getCreatedAt());
        insights.add(
          "Skill '" +
            skill +
            "' flagged as overclaimed (" +
            count +
            " occurrences)"
        );
      }
    }

    // High match score + lost = potential over-scoring
    if (
      "LOST".equals(f.getOutcome()) &&
      f.getRating() != null &&
      f.getRating() >= 4
    ) {
      insights.add(
        "High-rated provider lost — potential scoring calibration issue"
      );
    }

    return insights;
  }

  @Override
  public Map<String, Object> aggregate() {
    var skills = feedbackRepo
      .findLostFeedback()
      .stream()
      .flatMap(f ->
        f.getMissingSkills() != null
          ? f.getMissingSkills().stream()
          : Stream.empty()
      )
      .collect(Collectors.groupingBy(s -> s, Collectors.counting()));

    var reasons = feedbackRepo
      .findRecent(100)
      .stream()
      .collect(
        Collectors.groupingBy(
          f -> f.getPrimaryReason() != null ? f.getPrimaryReason() : "unknown",
          Collectors.counting()
        )
      );

    return Map.of(
      "skillGaps",
      skills,
      "reasons",
      reasons,
      "totalFeedback",
      feedbackRepo.count()
    );
  }

  @Transactional(readOnly = true)
  public List<FeedbackItem> findByCase(UUID caseId) {
    return feedbackRepo.findByCaseIdOrderByCreatedAtDesc(caseId);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> getSkillGaps() {
    return feedbackRepo
      .findLostFeedback()
      .stream()
      .flatMap(f ->
        f.getMissingSkills() != null
          ? f.getMissingSkills().stream()
          : Stream.empty()
      )
      .collect(Collectors.groupingBy(s -> s, Collectors.counting()))
      .entrySet()
      .stream()
      .map(e ->
        Map.<String, Object>of("skill", e.getKey(), "gapCount", e.getValue())
      )
      .sorted((a, b) ->
        Long.compare((Long) b.get("gapCount"), (Long) a.get("gapCount"))
      )
      .toList();
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> getReasons() {
    var total = (double) feedbackRepo.count();
    return feedbackRepo
      .countByReason()
      .stream()
      .map(row ->
        Map.<String, Object>of(
          "reason",
          (String) row[0],
          "count",
          (Long) row[1],
          "pct",
          total > 0 ? (Long) row[1] / total : 0.0
        )
      )
      .toList();
  }

  @Override
  public String type() {
    return "default";
  }

  // ─── Private ───────────────────────────────────────────

  private void computeInsights(FeedbackItem feedback) {
    try {
      var insights = analyze(feedback);
      if (!insights.isEmpty()) {
        log.info(
          "Computed {} insights for feedback: caseId={}",
          insights.size(),
          feedback.getCaseId()
        );
      }
    } catch (Exception e) {
      log.warn("Insight computation failed (non-blocking): {}", e.getMessage());
    }
  }

  private int upsertInsight(String type, String skillId, Instant seenAt) {
    var existing = insightRepo.findByInsightTypeAndSkillConceptId(
      type,
      skillId
    );
    if (existing.isPresent()) {
      var insight = existing.get();
      insight.setCount(insight.getCount() + 1);
      insight.setLastSeenAt(seenAt);
      insight.setTrend(insight.getCount() > 3 ? "rising" : "stable");
      return insightRepo.save(insight).getCount();
    } else {
      var insight = new FeedbackInsight()
        .setInsightType(type)
        .setSkillConceptId(skillId)
        .setFirstSeenAt(seenAt)
        .setLastSeenAt(seenAt);
      return insightRepo.save(insight).getCount();
    }
  }
}
