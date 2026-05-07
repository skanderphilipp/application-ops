// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Records a single matching execution for a case, capturing the prompt version, model
 * used, candidate pool size, and number of returned results. Parent of one or more
 * {@link MatchResult} records.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "match_run")
public class MatchRun {

  @Id
  private UUID id;

  @Column(name = "case_id", nullable = true)
  private UUID caseId;

  @Column(name = "project_offer_id")
  private UUID projectOfferId;

  @Column(name = "run_version", nullable = false, length = 16)
  private String runVersion;

  @Column(name = "prompt_key", length = 128)
  private String promptKey;

  @Column(length = 64)
  private String model;

  @Column(name = "total_candidates")
  private Integer totalCandidates;

  @Column(name = "returned_results")
  private Integer returnedResults;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    if (runVersion == null) runVersion = "1.0";
    createdAt = ClockHolder.now();
  }

  public UUID getId() {
    return id;
  }

  public MatchRun setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getCaseId() {
    return caseId;
  }

  public MatchRun setCaseId(UUID caseId) {
    this.caseId = caseId;
    return this;
  }

  public UUID getProjectOfferId() {
    return projectOfferId;
  }

  public MatchRun setProjectOfferId(UUID id) {
    this.projectOfferId = id;
    return this;
  }

  public String getRunVersion() {
    return runVersion;
  }

  public MatchRun setRunVersion(String v) {
    this.runVersion = v;
    return this;
  }

  public String getPromptKey() {
    return promptKey;
  }

  public MatchRun setPromptKey(String k) {
    this.promptKey = k;
    return this;
  }

  public String getModel() {
    return model;
  }

  public MatchRun setModel(String m) {
    this.model = m;
    return this;
  }

  public Integer getTotalCandidates() {
    return totalCandidates;
  }

  public MatchRun setTotalCandidates(Integer n) {
    this.totalCandidates = n;
    return this;
  }

  public Integer getReturnedResults() {
    return returnedResults;
  }

  public MatchRun setReturnedResults(Integer n) {
    this.returnedResults = n;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
