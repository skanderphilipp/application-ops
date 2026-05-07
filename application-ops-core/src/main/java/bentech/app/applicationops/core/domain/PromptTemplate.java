// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Versioned prompt template used for AI-driven matching and artifact generation.
 * Stores the template text, target model, temperature, and active flag.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "prompt_template")
public class PromptTemplate {

  @Id
  private UUID id;

  @Column(name = "prompt_key", nullable = false, length = 128)
  private String promptKey;

  @Column(nullable = false, length = 16)
  private String version;

  @Column(name = "template_text", nullable = false, columnDefinition = "TEXT")
  private String templateText;

  @Column(length = 64)
  private String model;

  private Double temperature;

  @Column(length = 512)
  private String description;

  @Column(nullable = false)
  private Boolean active = true;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    createdAt = ClockHolder.now();
  }

  // Getters / Setters

  public UUID getId() {
    return id;
  }

  public PromptTemplate setId(UUID id) {
    this.id = id;
    return this;
  }

  public String getPromptKey() {
    return promptKey;
  }

  public PromptTemplate setPromptKey(String k) {
    this.promptKey = k;
    return this;
  }

  public String getVersion() {
    return version;
  }

  public PromptTemplate setVersion(String v) {
    this.version = v;
    return this;
  }

  public String getTemplateText() {
    return templateText;
  }

  public PromptTemplate setTemplateText(String t) {
    this.templateText = t;
    return this;
  }

  public String getModel() {
    return model;
  }

  public PromptTemplate setModel(String m) {
    this.model = m;
    return this;
  }

  public Double getTemperature() {
    return temperature;
  }

  public PromptTemplate setTemperature(Double t) {
    this.temperature = t;
    return this;
  }

  public String getDescription() {
    return description;
  }

  public PromptTemplate setDescription(String d) {
    this.description = d;
    return this;
  }

  public Boolean getActive() {
    return active;
  }

  public PromptTemplate setActive(Boolean a) {
    this.active = a;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
