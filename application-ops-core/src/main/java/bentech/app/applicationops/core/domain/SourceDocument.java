// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * An uploaded source document (CV, certificate, portfolio, etc.) associated with a
 * provider or artifact. Tracks the original filename, content hash, extracted text,
 * and extraction status for downstream processing.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "source_document")
public class SourceDocument {

  @Id
  private UUID id;

  @Column(name = "owner_type", nullable = false, length = 32)
  private String ownerType;

  @Column(name = "owner_id", nullable = false)
  private UUID ownerId;

  @Column(name = "source_type", nullable = false, length = 32)
  private String sourceType;

  @Column(name = "original_filename")
  private String originalFilename;

  @Column(name = "content_type", length = 128)
  private String contentType;

  @Column(name = "raw_text", columnDefinition = "TEXT")
  private String rawText;

  @Column(name = "file_url")
  private String fileUrl;

  @Column(name = "content_hash", nullable = false, length = 64)
  private String contentHash;

  @Column(name = "extraction_status", nullable = false, length = 32)
  private String extractionStatus = "PENDING";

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

  public SourceDocument setId(UUID id) {
    this.id = id;
    return this;
  }

  public String getOwnerType() {
    return ownerType;
  }

  public SourceDocument setOwnerType(String t) {
    this.ownerType = t;
    return this;
  }

  public UUID getOwnerId() {
    return ownerId;
  }

  public SourceDocument setOwnerId(UUID id) {
    this.ownerId = id;
    return this;
  }

  public String getSourceType() {
    return sourceType;
  }

  public SourceDocument setSourceType(String t) {
    this.sourceType = t;
    return this;
  }

  public String getOriginalFilename() {
    return originalFilename;
  }

  public SourceDocument setOriginalFilename(String f) {
    this.originalFilename = f;
    return this;
  }

  public String getContentType() {
    return contentType;
  }

  public SourceDocument setContentType(String t) {
    this.contentType = t;
    return this;
  }

  public String getRawText() {
    return rawText;
  }

  public SourceDocument setRawText(String t) {
    this.rawText = t;
    return this;
  }

  public String getFileUrl() {
    return fileUrl;
  }

  public SourceDocument setFileUrl(String u) {
    this.fileUrl = u;
    return this;
  }

  public String getContentHash() {
    return contentHash;
  }

  public SourceDocument setContentHash(String h) {
    this.contentHash = h;
    return this;
  }

  public String getExtractionStatus() {
    return extractionStatus;
  }

  public SourceDocument setExtractionStatus(String s) {
    this.extractionStatus = s;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
