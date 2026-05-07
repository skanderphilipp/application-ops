// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.AiRunStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Records a single AI/LLM call for auditing, cost tracking, and prompt lineage.
 * Maps to the {@code ai_run} table created by V1 migration.
 * <p>
 */
@Entity
@Table(name = "ai_run")
public class AiRun {

  @Id
  private UUID id;

  @Column(name = "case_id", nullable = true)
  private UUID caseId;

  @Column(name = "task_type", nullable = false, length = 64)
  private String taskType;

  @Column(name = "prompt_key", nullable = false, length = 128)
  private String promptKey;

  @Column(name = "prompt_version", nullable = false, length = 16)
  private String promptVersion;

  @Column(nullable = false, length = 64)
  private String model;

  @Column(length = 8)
  private String temperature;

  @Column(name = "input_hash", nullable = false, length = 64)
  private String inputHash;

  @Column(name = "output_hash", length = 64)
  private String outputHash;

  @Column(name = "output_schema_version", length = 16)
  private String outputSchemaVersion;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private AiRunStatus status;

  @Column(name = "error_message", columnDefinition = "TEXT")
  private String errorMessage;

  @Column(name = "retry_count")
  private Integer retryCount;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    if (status == null) status = AiRunStatus.SUCCESS;
    if (retryCount == null) retryCount = 0;
    createdAt = ClockHolder.now();
  }

  // -- fluent setters / getters --

  public UUID getId() {
    return id;
  }

  public AiRun setId(UUID id) {
    this.id = id;
    return this;
  }

  public UUID getCaseId() {
    return caseId;
  }

  public AiRun setCaseId(UUID caseId) {
    this.caseId = caseId;
    return this;
  }

  public String getTaskType() {
    return taskType;
  }

  public AiRun setTaskType(String taskType) {
    this.taskType = taskType;
    return this;
  }

  public String getPromptKey() {
    return promptKey;
  }

  public AiRun setPromptKey(String promptKey) {
    this.promptKey = promptKey;
    return this;
  }

  public String getPromptVersion() {
    return promptVersion;
  }

  public AiRun setPromptVersion(String promptVersion) {
    this.promptVersion = promptVersion;
    return this;
  }

  public String getModel() {
    return model;
  }

  public AiRun setModel(String model) {
    this.model = model;
    return this;
  }

  public String getTemperature() {
    return temperature;
  }

  public AiRun setTemperature(String temperature) {
    this.temperature = temperature;
    return this;
  }

  public String getInputHash() {
    return inputHash;
  }

  public AiRun setInputHash(String inputHash) {
    this.inputHash = inputHash;
    return this;
  }

  public String getOutputHash() {
    return outputHash;
  }

  public AiRun setOutputHash(String outputHash) {
    this.outputHash = outputHash;
    return this;
  }

  public String getOutputSchemaVersion() {
    return outputSchemaVersion;
  }

  public AiRun setOutputSchemaVersion(String outputSchemaVersion) {
    this.outputSchemaVersion = outputSchemaVersion;
    return this;
  }

  public AiRunStatus getStatus() {
    return status;
  }

  public AiRun setStatus(AiRunStatus status) {
    this.status = status;
    return this;
  }

  public String getErrorMessage() {
    return errorMessage;
  }

  public AiRun setErrorMessage(String errorMessage) {
    this.errorMessage = errorMessage;
    return this;
  }

  public Integer getRetryCount() {
    return retryCount;
  }

  public AiRun setRetryCount(Integer retryCount) {
    this.retryCount = retryCount;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public AiRun setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
    return this;
  }
}
