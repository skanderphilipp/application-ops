// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import bentech.app.applicationops.api.dto.RequestDtos.RecordFeedbackRequest;
import bentech.app.applicationops.core.domain.FeedbackItem;
import bentech.app.applicationops.core.service.FeedbackService;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Feedback Learning API — validated DTOs, no raw Maps.
 *
 */
@RestController
@RequestMapping("/api/v1")
public class FeedbackController {

  private final FeedbackService feedbackService;

  public FeedbackController(FeedbackService feedbackService) {
    this.feedbackService = feedbackService;
  }

  @PostMapping("/cases/{caseId}/feedback")
  public ResponseEntity<Map<String, Object>> recordFeedback(
    @PathVariable UUID caseId,
    @Valid @RequestBody RecordFeedbackRequest body
  ) {
    var feedback = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome(body.outcome())
      .setPrimaryReason(body.primaryReason())
      .setRating(body.rating())
      .setComment(body.comment())
      .setReviewerId(body.reviewerId());

    if (body.missingSkills() != null) feedback.setMissingSkills(
      body.missingSkills()
    );
    if (body.overclaimedSkills() != null) feedback.setOverclaimedSkills(
      body.overclaimedSkills()
    );

    var saved = feedbackService.store(feedback);
    var insights = feedbackService.analyze(saved);

    return ResponseEntity.ok(
      Map.of(
        "feedbackId",
        saved.getId().toString(),
        "insights",
        insights,
        "status",
        "RECORDED"
      )
    );
  }

  @GetMapping("/cases/{caseId}/feedback")
  public ResponseEntity<List<FeedbackItem>> getFeedback(
    @PathVariable UUID caseId
  ) {
    return ResponseEntity.ok(feedbackService.findByCase(caseId));
  }

  @GetMapping("/analytics/feedback/skills")
  public ResponseEntity<List<Map<String, Object>>> getSkillGaps() {
    return ResponseEntity.ok(feedbackService.getSkillGaps());
  }

  @GetMapping("/analytics/feedback/reasons")
  public ResponseEntity<List<Map<String, Object>>> getReasons() {
    return ResponseEntity.ok(feedbackService.getReasons());
  }
}
