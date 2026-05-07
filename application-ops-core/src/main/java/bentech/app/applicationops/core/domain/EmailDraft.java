// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * An email draft associated with a matching case, supporting DRAFT, SCHEDULED, and SENT
 * statuses. Used for outreach to providers or clients during the matching workflow.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_draft")
public class EmailDraft {

  @Id
  private UUID id;

  @Column(name = "case_id", nullable = false)
  private UUID caseId;

  @Column(nullable = false, length = 32)
  private String type;

  private String subject;

  @Column(columnDefinition = "TEXT")
  private String body;

  @Column(name = "recipient_email")
  private String recipientEmail;

  @Column(name = "recipient_name")
  private String recipientName;

  @Column(nullable = false, length = 32)
  private String status = "DRAFT";

  @Column(name = "scheduled_at")
  private Instant scheduledAt;

  @Column(name = "sent_at")
  private Instant sentAt;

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

  public EmailDraft setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getCaseId() {
    return caseId;
  }

  public EmailDraft setCaseId(UUID id) {
    this.caseId = id;
    return this;
  }

  public String getType() {
    return type;
  }

  public EmailDraft setType(String t) {
    this.type = t;
    return this;
  }

  public String getSubject() {
    return subject;
  }

  public EmailDraft setSubject(String s) {
    this.subject = s;
    return this;
  }

  public String getBody() {
    return body;
  }

  public EmailDraft setBody(String b) {
    this.body = b;
    return this;
  }

  public String getRecipientEmail() {
    return recipientEmail;
  }

  public EmailDraft setRecipientEmail(String e) {
    this.recipientEmail = e;
    return this;
  }

  public String getRecipientName() {
    return recipientName;
  }

  public EmailDraft setRecipientName(String n) {
    this.recipientName = n;
    return this;
  }

  public String getStatus() {
    return status;
  }

  public EmailDraft setStatus(String s) {
    this.status = s;
    return this;
  }

  public Instant getScheduledAt() {
    return scheduledAt;
  }

  public EmailDraft setScheduledAt(Instant t) {
    this.scheduledAt = t;
    return this;
  }

  public Instant getSentAt() {
    return sentAt;
  }

  public EmailDraft setSentAt(Instant t) {
    this.sentAt = t;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
