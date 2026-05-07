// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Represents a service provider (freelancer or company) with skills, experience,
 * certifications, and metadata used for matching against project opportunities.
 * Supports both person-level and company-level fields via {@code ProviderType}.
 * <p>
 */

import bentech.app.applicationops.core.config.ClockHolder;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "provider_profile")
public class ProviderProfile {

  @Id
  private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private ProviderType type;

  // --- Person fields ---
  @Column(name = "full_name")
  private String fullName;

  @Column(name = "\"current_role\"")
  private String currentRole;

  @Column(length = 32)
  private String seniority;

  @Column(columnDefinition = "text[]")
  private List<String> skills;

  @Column(columnDefinition = "text[]")
  private List<String> certifications;

  @Column(name = "years_of_experience")
  private Integer yearsOfExperience;

  // --- Company fields ---
  @Column(name = "company_name")
  private String companyName;

  @Column(name = "company_description", columnDefinition = "TEXT")
  private String companyDescription;

  @Column(name = "company_website")
  private String companyWebsite;

  @Column(name = "team_size")
  private Integer teamSize;

  @Column(name = "service_categories", columnDefinition = "text[]")
  private List<String> serviceCategories;

  @Column(columnDefinition = "text[]")
  private List<String> industries;

  // --- Common fields ---
  @Size(max = 5000, message = "Summary must be <= 5000 characters")
  @Column(nullable = false, columnDefinition = "TEXT")
  private String summary;

  @Column(columnDefinition = "text[]")
  private List<String> tags;

  @Column(name = "past_case_ids", columnDefinition = "uuid[]")
  private List<UUID> pastCaseIds;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private String metadata;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private ProfileStatus status;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @PrePersist
  protected void onCreate() {
    if (id == null) id = UUID.randomUUID();
    if (status == null) status = ProfileStatus.ACTIVE;
    updatedAt = ClockHolder.now();
  }

  @PreUpdate
  protected void onUpdate() {
    updatedAt = ClockHolder.now();
  }

  // --- Builder-style setters (Lombok-free) ---

  public UUID getId() {
    return id;
  }

  public ProviderProfile setId(UUID id) {
    this.id = id;
    return this;
  }

  public ProviderType getType() {
    return type;
  }

  public ProviderProfile setType(ProviderType type) {
    this.type = type;
    return this;
  }

  public String getFullName() {
    return fullName;
  }

  public ProviderProfile setFullName(String fullName) {
    this.fullName = fullName;
    return this;
  }

  public String getCurrentRole() {
    return currentRole;
  }

  public ProviderProfile setCurrentRole(String currentRole) {
    this.currentRole = currentRole;
    return this;
  }

  public String getSeniority() {
    return seniority;
  }

  public ProviderProfile setSeniority(String seniority) {
    this.seniority = seniority;
    return this;
  }

  public List<String> getSkills() {
    return skills;
  }

  public ProviderProfile setSkills(List<String> skills) {
    this.skills = skills;
    return this;
  }

  public List<String> getCertifications() {
    return certifications;
  }

  public ProviderProfile setCertifications(List<String> certifications) {
    this.certifications = certifications;
    return this;
  }

  public Integer getYearsOfExperience() {
    return yearsOfExperience;
  }

  public ProviderProfile setYearsOfExperience(Integer yearsOfExperience) {
    this.yearsOfExperience = yearsOfExperience;
    return this;
  }

  public String getCompanyName() {
    return companyName;
  }

  public ProviderProfile setCompanyName(String companyName) {
    this.companyName = companyName;
    return this;
  }

  public String getCompanyDescription() {
    return companyDescription;
  }

  public ProviderProfile setCompanyDescription(String companyDescription) {
    this.companyDescription = companyDescription;
    return this;
  }

  public String getCompanyWebsite() {
    return companyWebsite;
  }

  public ProviderProfile setCompanyWebsite(String companyWebsite) {
    this.companyWebsite = companyWebsite;
    return this;
  }

  public Integer getTeamSize() {
    return teamSize;
  }

  public ProviderProfile setTeamSize(Integer teamSize) {
    this.teamSize = teamSize;
    return this;
  }

  public List<String> getServiceCategories() {
    return serviceCategories;
  }

  public ProviderProfile setServiceCategories(List<String> serviceCategories) {
    this.serviceCategories = serviceCategories;
    return this;
  }

  public List<String> getIndustries() {
    return industries;
  }

  public ProviderProfile setIndustries(List<String> industries) {
    this.industries = industries;
    return this;
  }

  public String getSummary() {
    return summary;
  }

  public ProviderProfile setSummary(String summary) {
    this.summary = summary;
    return this;
  }

  public List<String> getTags() {
    return tags;
  }

  public ProviderProfile setTags(List<String> tags) {
    this.tags = tags;
    return this;
  }

  public List<UUID> getPastCaseIds() {
    return pastCaseIds;
  }

  public ProviderProfile setPastCaseIds(List<UUID> pastCaseIds) {
    this.pastCaseIds = pastCaseIds;
    return this;
  }

  public String getMetadata() {
    return metadata;
  }

  public ProviderProfile setMetadata(String metadata) {
    this.metadata = metadata;
    return this;
  }

  public ProfileStatus getStatus() {
    return status;
  }

  public ProviderProfile setStatus(ProfileStatus status) {
    this.status = status;
    return this;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public ProviderProfile setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
    return this;
  }
}
