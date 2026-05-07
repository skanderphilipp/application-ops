// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * A versioned, structured output generated during the matching workflow (e.g. CV,
 * company profile, proposal). Stores JSONB payload with evidence references, source
 * document links, AI run attribution, and review status.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.ArtifactStatus;
import bentech.app.applicationops.core.domain.enums.ArtifactType;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "structured_artifact")
public class StructuredArtifact {

  @Id
  private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(name = "artifact_type", nullable = false, length = 32)
  private ArtifactType artifactType;

  @Column(name = "owner_type", nullable = false, length = 32)
  private String ownerType;

  @Column(name = "owner_id", nullable = false)
  private UUID ownerId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private ArtifactStatus status;

  @Column(name = "schema_version", nullable = false, length = 16)
  private String schemaVersion = "1.0";

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb", nullable = false)
  private String data;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "evidence_refs", columnDefinition = "jsonb")
  private String evidenceRefs;

  @Column(name = "source_document_ids", columnDefinition = "uuid[]")
  private List<UUID> sourceDocumentIds;

  @Column(name = "generated_by_ai_run_id")
  private UUID generatedByAiRunId;

  @Column(nullable = false)
  private Integer version;

  @Column(name = "reviewed_by")
  private UUID reviewedBy;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    if (schemaVersion == null) schemaVersion = "1.0";
    if (status == null) status = ArtifactStatus.DRAFT;
    if (version == null) version = 1;
    var now = ClockHolder.now();
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  protected void onUpdate() {
    updatedAt = ClockHolder.now();
  }

  public UUID getId() {
    return id;
  }

  public StructuredArtifact setId(UUID id) {
    this.id = id;
    return this;
  }

  public ArtifactType getArtifactType() {
    return artifactType;
  }

  public StructuredArtifact setArtifactType(ArtifactType t) {
    this.artifactType = t;
    return this;
  }

  public String getOwnerType() {
    return ownerType;
  }

  public StructuredArtifact setOwnerType(String t) {
    this.ownerType = t;
    return this;
  }

  public UUID getOwnerId() {
    return ownerId;
  }

  public StructuredArtifact setOwnerId(UUID id) {
    this.ownerId = id;
    return this;
  }

  public ArtifactStatus getStatus() {
    return status;
  }

  public StructuredArtifact setStatus(ArtifactStatus s) {
    this.status = s;
    return this;
  }

  public String getSchemaVersion() {
    return schemaVersion;
  }

  public StructuredArtifact setSchemaVersion(String v) {
    this.schemaVersion = v;
    return this;
  }

  public String getData() {
    return data;
  }

  public StructuredArtifact setData(String d) {
    this.data = d;
    return this;
  }

  public String getEvidenceRefs() {
    return evidenceRefs;
  }

  public StructuredArtifact setEvidenceRefs(String r) {
    this.evidenceRefs = r;
    return this;
  }

  public List<UUID> getSourceDocumentIds() {
    return sourceDocumentIds;
  }

  public StructuredArtifact setSourceDocumentIds(List<UUID> ids) {
    this.sourceDocumentIds = ids;
    return this;
  }

  public UUID getGeneratedByAiRunId() {
    return generatedByAiRunId;
  }

  public StructuredArtifact setGeneratedByAiRunId(UUID id) {
    this.generatedByAiRunId = id;
    return this;
  }

  public Integer getVersion() {
    return version;
  }

  public StructuredArtifact setVersion(Integer v) {
    this.version = v;
    return this;
  }

  public UUID getReviewedBy() {
    return reviewedBy;
  }

  public StructuredArtifact setReviewedBy(UUID id) {
    this.reviewedBy = id;
    return this;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }

  public StructuredArtifact setReviewedAt(Instant at) {
    this.reviewedAt = at;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
