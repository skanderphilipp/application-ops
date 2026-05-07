// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

import bentech.app.applicationops.core.config.ClockHolder;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Normalized skill concept family.
 * Maps a skill name to its canonical concept, related skills, and transferable
 * equivalents. Acts as a cache — LLM is called once per unique skill, then results
 * are persisted.
 *
 */
@Entity
@Table(name = "skill_concept")
public class SkillConcept {

  @Id
  @Column(name = "skill_name", length = 128)
  private String skillName;

  @Column(name = "canonical_concept", nullable = false, length = 128)
  private String canonicalConcept;

  @Column(name = "aliases", columnDefinition = "text[]")
  private List<String> aliases;

  @Column(name = "related_skills", columnDefinition = "text[]")
  private List<String> relatedSkills;

  @Column(name = "transferable_to", columnDefinition = "text[]")
  private List<String> transferableTo;

  @Column(name = "transferability_scores")
  private List<Double> transferabilityScores;

  @Column(length = 32)
  private String source;

  @Column(name = "usage_count")
  private Integer usageCount;

  @Column(name = "last_used_at")
  private Instant lastUsedAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @PrePersist
  protected void onCreate() {
    if (createdAt == null) createdAt = ClockHolder.now();
    if (usageCount == null) usageCount = 1;
    if (source == null) source = "LLM";
  }

  public String getSkillName() {
    return skillName;
  }

  public SkillConcept setSkillName(String s) {
    this.skillName = s;
    return this;
  }

  public String getCanonicalConcept() {
    return canonicalConcept;
  }

  public SkillConcept setCanonicalConcept(String s) {
    this.canonicalConcept = s;
    return this;
  }

  public List<String> getAliases() {
    return aliases;
  }

  public SkillConcept setAliases(List<String> l) {
    this.aliases = l;
    return this;
  }

  public List<String> getRelatedSkills() {
    return relatedSkills;
  }

  public SkillConcept setRelatedSkills(List<String> l) {
    this.relatedSkills = l;
    return this;
  }

  public List<String> getTransferableTo() {
    return transferableTo;
  }

  public SkillConcept setTransferableTo(List<String> l) {
    this.transferableTo = l;
    return this;
  }

  public List<Double> getTransferabilityScores() {
    return transferabilityScores;
  }

  public SkillConcept setTransferabilityScores(List<Double> l) {
    this.transferabilityScores = l;
    return this;
  }

  public String getSource() {
    return source;
  }

  public SkillConcept setSource(String s) {
    this.source = s;
    return this;
  }

  public Integer getUsageCount() {
    return usageCount;
  }

  public SkillConcept setUsageCount(Integer n) {
    this.usageCount = n;
    return this;
  }

  public Instant getLastUsedAt() {
    return lastUsedAt;
  }

  public SkillConcept setLastUsedAt(Instant t) {
    this.lastUsedAt = t;
    return this;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  /** Increments usage counter and updates last_used_at. */
  public void markUsed() {
    this.usageCount = (this.usageCount != null ? this.usageCount : 0) + 1;
    this.lastUsedAt = ClockHolder.now();
  }

  /** Returns all skill names this concept normalizes to (aliases + related + transferable). */
  public List<String> normalizedSkillNames() {
    var result = new ArrayList<String>();
    result.add(canonicalConcept);
    if (aliases != null) result.addAll(aliases);
    if (relatedSkills != null) result.addAll(relatedSkills);
    if (transferableTo != null) result.addAll(transferableTo);
    return result;
  }
}
