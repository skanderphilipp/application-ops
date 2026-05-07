// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * A piece of verifiable evidence supporting a provider's skill claims (e.g. project
 * reports, certifications, publications). Contains a confidence score and references
 * to related skill concepts.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "evidence_item")
public class EvidenceItem {

  @Id
  private UUID id;

  @Column(name = "provider_profile_id", nullable = false)
  private UUID providerProfileId;

  @Enumerated(EnumType.STRING)
  @Column(name = "evidence_type", nullable = false, length = 32)
  private EvidenceType evidenceType;

  @Column(nullable = false)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "related_skill_concept_ids", columnDefinition = "text[]")
  private List<String> relatedSkillConceptIds;

  @Column(nullable = false)
  private Double confidence = 1.0;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "source_refs", columnDefinition = "jsonb")
  private String sourceRefs;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    createdAt = ClockHolder.now();
  }

  public UUID getId() {
    return id;
  }

  public EvidenceItem setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getProviderProfileId() {
    return providerProfileId;
  }

  public EvidenceItem setProviderProfileId(UUID id) {
    this.providerProfileId = id;
    return this;
  }

  public EvidenceType getEvidenceType() {
    return evidenceType;
  }

  public EvidenceItem setEvidenceType(EvidenceType t) {
    this.evidenceType = t;
    return this;
  }

  public String getTitle() {
    return title;
  }

  public EvidenceItem setTitle(String t) {
    this.title = t;
    return this;
  }

  public String getDescription() {
    return description;
  }

  public EvidenceItem setDescription(String d) {
    this.description = d;
    return this;
  }

  public List<String> getRelatedSkillConceptIds() {
    return relatedSkillConceptIds;
  }

  public EvidenceItem setRelatedSkillConceptIds(List<String> ids) {
    this.relatedSkillConceptIds = ids;
    return this;
  }

  public Double getConfidence() {
    return confidence;
  }

  public EvidenceItem setConfidence(Double c) {
    this.confidence = c;
    return this;
  }

  public String getSourceRefs() {
    return sourceRefs;
  }

  public EvidenceItem setSourceRefs(String refs) {
    this.sourceRefs = refs;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
