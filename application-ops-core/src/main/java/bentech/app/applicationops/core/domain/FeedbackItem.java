// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Captures qualitative feedback on a closed matching case, including outcome, primary
 * reason, missing or overclaimed skills, rating, and reviewer commentary.
 * <p>
 */

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "feedback_item")
public class FeedbackItem {

  @Id
  private UUID id;

  @Column(name = "case_id", nullable = false)
  private UUID caseId;

  @Column(nullable = false, length = 16)
  private String outcome;

  @Column(name = "primary_reason", length = 64)
  private String primaryReason;

  @Column(name = "missing_skills", columnDefinition = "text[]")
  private List<String> missingSkills;

  @Column(name = "overclaimed_skills", columnDefinition = "text[]")
  private List<String> overclaimedSkills;

  private Integer rating;

  @Column(columnDefinition = "TEXT")
  private String comment;

  @Column(name = "reviewer_id", length = 128)
  private String reviewerId;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    createdAt = Instant.now();
  }

  public UUID getId() {
    return id;
  }

  public FeedbackItem setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getCaseId() {
    return caseId;
  }

  public FeedbackItem setCaseId(UUID id) {
    this.caseId = id;
    return this;
  }

  public String getOutcome() {
    return outcome;
  }

  public FeedbackItem setOutcome(String o) {
    this.outcome = o;
    return this;
  }

  public String getPrimaryReason() {
    return primaryReason;
  }

  public FeedbackItem setPrimaryReason(String r) {
    this.primaryReason = r;
    return this;
  }

  public List<String> getMissingSkills() {
    return missingSkills;
  }

  public FeedbackItem setMissingSkills(List<String> s) {
    this.missingSkills = s;
    return this;
  }

  public List<String> getOverclaimedSkills() {
    return overclaimedSkills;
  }

  public FeedbackItem setOverclaimedSkills(List<String> s) {
    this.overclaimedSkills = s;
    return this;
  }

  public Integer getRating() {
    return rating;
  }

  public FeedbackItem setRating(Integer r) {
    this.rating = r;
    return this;
  }

  public String getComment() {
    return comment;
  }

  public FeedbackItem setComment(String c) {
    this.comment = c;
    return this;
  }

  public String getReviewerId() {
    return reviewerId;
  }

  public FeedbackItem setReviewerId(String r) {
    this.reviewerId = r;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
