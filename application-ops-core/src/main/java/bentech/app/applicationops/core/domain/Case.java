// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Central aggregate root representing a matching case between a project offer and a
 * provider profile. Covers the full lifecycle from {@code NEW} through {@code MATCHING},
 * {@code REVIEW}, {@code APPROVED}, {@code SUBMITTED} to {@code WON}/{@code LOST}.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.CaseOutcome;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.domain.enums.CaseType;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "app_case")
public class Case {

  @Id
  private UUID id;

  @Column(name = "project_offer_id", nullable = false)
  private UUID projectOfferId;

  @Column(name = "provider_profile_id")
  private UUID providerProfileId;

  @Enumerated(EnumType.STRING)
  @Column(name = "case_type", nullable = false, length = 32)
  private CaseType caseType;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private CaseStatus status;

  @Column(name = "match_score")
  private Double matchScore;

  @Column(name = "positioning_statement", columnDefinition = "TEXT")
  private String positioningStatement;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private String metadata;

  @Enumerated(EnumType.STRING)
  @Column(length = 32)
  private CaseOutcome outcome;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "submitted_at")
  private Instant submittedAt;

  @Column(name = "closed_at")
  private Instant closedAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    if (caseType == null) caseType = CaseType.APPLICATION;
    if (status == null) status = CaseStatus.NEW;
    createdAt = ClockHolder.now();
  }

  public UUID getId() {
    return id;
  }

  public Case setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getProjectOfferId() {
    return projectOfferId;
  }

  public Case setProjectOfferId(UUID id) {
    this.projectOfferId = id;
    return this;
  }

  public UUID getProviderProfileId() {
    return providerProfileId;
  }

  public Case setProviderProfileId(UUID id) {
    this.providerProfileId = id;
    return this;
  }

  public CaseType getCaseType() {
    return caseType;
  }

  public Case setCaseType(CaseType caseType) {
    this.caseType = caseType;
    return this;
  }

  public CaseStatus getStatus() {
    return status;
  }

  public Case setStatus(CaseStatus status) {
    this.status = status;
    return this;
  }

  public Double getMatchScore() {
    return matchScore;
  }

  public Case setMatchScore(Double matchScore) {
    this.matchScore = matchScore;
    return this;
  }

  public String getPositioningStatement() {
    return positioningStatement;
  }

  public Case setPositioningStatement(String statement) {
    this.positioningStatement = statement;
    return this;
  }

  public String getMetadata() {
    return metadata;
  }

  public Case setMetadata(String metadata) {
    this.metadata = metadata;
    return this;
  }

  public CaseOutcome getOutcome() {
    return outcome;
  }

  public Case setOutcome(CaseOutcome outcome) {
    this.outcome = outcome;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getSubmittedAt() {
    return submittedAt;
  }

  public Case setSubmittedAt(Instant submittedAt) {
    this.submittedAt = submittedAt;
    return this;
  }

  public Instant getClosedAt() {
    return closedAt;
  }

  public Case setClosedAt(Instant closedAt) {
    this.closedAt = closedAt;
    return this;
  }
}
