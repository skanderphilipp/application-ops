// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * An individual match score between a case and a provider profile, produced during a
 * {@link MatchRun}. Includes overall score, dimensional subscores (requirement,
 * experience, capacity), matching points, gaps, highlights, and a rationale.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "match_result")
public class MatchResult {

  @Id
  private UUID id;

  @Column(name = "match_run_id", nullable = false)
  private UUID matchRunId;

  @Column(name = "case_id", nullable = true)
  private UUID caseId;

  @Column(name = "project_offer_id")
  private UUID projectOfferId;

  @Column(name = "provider_profile_id", nullable = false)
  private UUID providerProfileId;

  @Column(name = "overall_score", nullable = false)
  private Double overallScore;

  @Column(name = "requirement_score")
  private Double requirementScore;

  @Column(name = "experience_score")
  private Double experienceScore;

  @Column(name = "capacity_score")
  private Double capacityScore;

  @Column(name = "matching_points", columnDefinition = "text[]")
  private List<String> matchingPoints;

  @Column(columnDefinition = "text[]")
  private List<String> gaps;

  @Column(columnDefinition = "text[]")
  private List<String> highlights;

  @Column(name = "match_rationale", columnDefinition = "TEXT")
  private String matchRationale;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  /** Provider's updatedAt at the time this match was computed.
   *  Used to detect stale matches when the provider's profile changes. */
  @Column(name = "provider_updated_at")
  private Instant providerUpdatedAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    createdAt = ClockHolder.now();
  }

  public UUID getId() {
    return id;
  }

  public MatchResult setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getMatchRunId() {
    return matchRunId;
  }

  public MatchResult setMatchRunId(UUID id) {
    this.matchRunId = id;
    return this;
  }

  public UUID getCaseId() {
    return caseId;
  }

  public MatchResult setCaseId(UUID id) {
    this.caseId = id;
    return this;
  }

  public UUID getProjectOfferId() {
    return projectOfferId;
  }

  public MatchResult setProjectOfferId(UUID id) {
    this.projectOfferId = id;
    return this;
  }

  public UUID getProviderProfileId() {
    return providerProfileId;
  }

  public MatchResult setProviderProfileId(UUID id) {
    this.providerProfileId = id;
    return this;
  }

  public Double getOverallScore() {
    return overallScore;
  }

  public MatchResult setOverallScore(Double s) {
    this.overallScore = s;
    return this;
  }

  public Double getRequirementScore() {
    return requirementScore;
  }

  public MatchResult setRequirementScore(Double s) {
    this.requirementScore = s;
    return this;
  }

  public Double getExperienceScore() {
    return experienceScore;
  }

  public MatchResult setExperienceScore(Double s) {
    this.experienceScore = s;
    return this;
  }

  public Double getCapacityScore() {
    return capacityScore;
  }

  public MatchResult setCapacityScore(Double s) {
    this.capacityScore = s;
    return this;
  }

  public List<String> getMatchingPoints() {
    return matchingPoints;
  }

  public MatchResult setMatchingPoints(List<String> p) {
    this.matchingPoints = p;
    return this;
  }

  public List<String> getGaps() {
    return gaps;
  }

  public MatchResult setGaps(List<String> g) {
    this.gaps = g;
    return this;
  }

  public List<String> getHighlights() {
    return highlights;
  }

  public MatchResult setHighlights(List<String> h) {
    this.highlights = h;
    return this;
  }

  public String getMatchRationale() {
    return matchRationale;
  }

  public MatchResult setMatchRationale(String r) {
    this.matchRationale = r;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getProviderUpdatedAt() {
    return providerUpdatedAt;
  }

  public MatchResult setProviderUpdatedAt(Instant providerUpdatedAt) {
    this.providerUpdatedAt = providerUpdatedAt;
    return this;
  }
}
