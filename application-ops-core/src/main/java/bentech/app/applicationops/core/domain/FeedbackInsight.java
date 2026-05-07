// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Aggregated insight derived from feedback trends over time (e.g. frequently missing
 * or overclaimed skills), tracked with count and trend direction.
 * <p>
 */

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "feedback_insight")
public class FeedbackInsight {

  @Id
  private UUID id;

  @Column(name = "insight_type", nullable = false, length = 32)
  private String insightType;

  @Column(name = "skill_concept_id", length = 128)
  private String skillConceptId;

  @Column(nullable = false)
  private Integer count = 1;

  @Column(length = 16)
  private String trend = "stable";

  @Column(name = "first_seen_at", nullable = false)
  private Instant firstSeenAt;

  @Column(name = "last_seen_at", nullable = false)
  private Instant lastSeenAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    var now = Instant.now();
    if (firstSeenAt == null) firstSeenAt = now;
    lastSeenAt = now;
  }

  public UUID getId() {
    return id;
  }

  public FeedbackInsight setId(UUID id) {
    this.id = id;
    return this;
  }

  public String getInsightType() {
    return insightType;
  }

  public FeedbackInsight setInsightType(String t) {
    this.insightType = t;
    return this;
  }

  public String getSkillConceptId() {
    return skillConceptId;
  }

  public FeedbackInsight setSkillConceptId(String s) {
    this.skillConceptId = s;
    return this;
  }

  public Integer getCount() {
    return count;
  }

  public FeedbackInsight setCount(Integer c) {
    this.count = c;
    return this;
  }

  public String getTrend() {
    return trend;
  }

  public FeedbackInsight setTrend(String t) {
    this.trend = t;
    return this;
  }

  public Instant getFirstSeenAt() {
    return firstSeenAt;
  }

  public FeedbackInsight setFirstSeenAt(Instant t) {
    this.firstSeenAt = t;
    return this;
  }

  public Instant getLastSeenAt() {
    return lastSeenAt;
  }

  public FeedbackInsight setLastSeenAt(Instant t) {
    this.lastSeenAt = t;
    return this;
  }
}
