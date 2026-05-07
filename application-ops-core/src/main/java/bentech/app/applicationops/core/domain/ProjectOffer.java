// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Represents an inbound project opportunity from various origins (scrapers, job boards,
 * direct client, etc.). Tracks title, description, requirements, deadlines, and the
 * originating source.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.OfferOrigin;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "project_offer")
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
public class ProjectOffer {

  @Id
  private UUID id;

  @Column(nullable = false)
  private String title;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private OfferOrigin origin;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private OfferStatus status;

  /** Source URL for SCRAPER/PLATFORM origins (job board link, etc.) */
  @Column(name = "source_url", length = 2048)
  private String sourceUrl;

  @Column(name = "client_contact_info", columnDefinition = "TEXT")
  private String clientContactInfo;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private String requirements;

  private Instant deadline;

  @Column(name = "received_at")
  private Instant receivedAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    if (origin == null) origin = OfferOrigin.INBOUND;
    if (status == null) status = OfferStatus.NEW;
    createdAt = ClockHolder.now();
  }

  // Getters / Setters
  public UUID getId() {
    return id;
  }

  public ProjectOffer setId(UUID id) {
    this.id = id;
    return this;
  }

  public String getTitle() {
    return title;
  }

  public ProjectOffer setTitle(String t) {
    this.title = t;
    return this;
  }

  public String getDescription() {
    return description;
  }

  public ProjectOffer setDescription(String d) {
    this.description = d;
    return this;
  }

  public OfferOrigin getOrigin() {
    return origin;
  }

  public ProjectOffer setOrigin(OfferOrigin o) {
    this.origin = o;
    return this;
  }

  public OfferStatus getStatus() {
    return status;
  }

  public ProjectOffer setStatus(OfferStatus s) {
    this.status = s;
    return this;
  }

  public String getSourceUrl() {
    return sourceUrl;
  }

  public ProjectOffer setSourceUrl(String u) {
    this.sourceUrl = u;
    return this;
  }

  public String getClientContactInfo() {
    return clientContactInfo;
  }

  public ProjectOffer setClientContactInfo(String i) {
    this.clientContactInfo = i;
    return this;
  }

  public String getRequirements() {
    return requirements;
  }

  public ProjectOffer setRequirements(String r) {
    this.requirements = r;
    return this;
  }

  public Instant getDeadline() {
    return deadline;
  }

  public ProjectOffer setDeadline(Instant d) {
    this.deadline = d;
    return this;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }

  public ProjectOffer setReceivedAt(Instant r) {
    this.receivedAt = r;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
