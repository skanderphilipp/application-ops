// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * An assertion that a provider possesses a specific skill, backed by one or more
 * {@link EvidenceItem} references. Records strength, recency, and confidence.
 * Uniquely constrained per provider and skill concept.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.SkillRecency;
import bentech.app.applicationops.core.domain.enums.SkillStrength;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
  name = "skill_evidence",
  uniqueConstraints = @UniqueConstraint(
    columnNames = { "provider_profile_id", "skill_concept_id" }
  )
)
public class SkillEvidence {

  @Id
  private UUID id;

  @Column(name = "provider_profile_id", nullable = false)
  private UUID providerProfileId;

  @Column(name = "skill_concept_id", nullable = false, length = 128)
  private String skillConceptId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private SkillStrength strength;

  @Column(name = "evidence_item_ids", columnDefinition = "uuid[]")
  private List<UUID> evidenceItemIds;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private SkillRecency recency = SkillRecency.CURRENT;

  @Column(nullable = false)
  private Double confidence = 1.0;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    updatedAt = ClockHolder.now();
  }

  @PreUpdate
  protected void onUpdate() {
    updatedAt = ClockHolder.now();
  }

  public UUID getId() {
    return id;
  }

  public SkillEvidence setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getProviderProfileId() {
    return providerProfileId;
  }

  public SkillEvidence setProviderProfileId(UUID id) {
    this.providerProfileId = id;
    return this;
  }

  public String getSkillConceptId() {
    return skillConceptId;
  }

  public SkillEvidence setSkillConceptId(String id) {
    this.skillConceptId = id;
    return this;
  }

  public SkillStrength getStrength() {
    return strength;
  }

  public SkillEvidence setStrength(SkillStrength s) {
    this.strength = s;
    return this;
  }

  public List<UUID> getEvidenceItemIds() {
    return evidenceItemIds;
  }

  public SkillEvidence setEvidenceItemIds(List<UUID> ids) {
    this.evidenceItemIds = ids;
    return this;
  }

  public SkillRecency getRecency() {
    return recency;
  }

  public SkillEvidence setRecency(SkillRecency r) {
    this.recency = r;
    return this;
  }

  public Double getConfidence() {
    return confidence;
  }

  public SkillEvidence setConfidence(Double c) {
    this.confidence = c;
    return this;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
