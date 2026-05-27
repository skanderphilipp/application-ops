// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Default data quality assessment — checks completeness against field requirements.
 * Two-phase: CRITICAL (must-have) and RECOMMENDED (should-have).
 *
 */
@Component
public class DefaultDataQualityService implements DataQualityService {

  private static final Logger log = LoggerFactory.getLogger(
    DefaultDataQualityService.class
  );

  private static final int MIN_SKILLS = 3;
  private static final int MIN_SUMMARY_CHARS = 50;
  private static final int MIN_DESCRIPTION_CHARS = 100;

  @Override
  public DataQualityResult assess(ProviderProfile p) {
    var gaps = new ArrayList<DataQualityResult.Gap>();
    boolean isPerson = p.getType() == ProviderType.INDIVIDUAL_FREELANCER;

    // ── CRITICAL ─────────────────────────────────────────
    if (isPerson && isBlank(p.getFullName())) {
      gaps.add(gap("fullName", "CRITICAL", "Name is missing", "Add full name"));
    }
    if (!isPerson && isBlank(p.getCompanyName())) {
      gaps.add(
        gap(
          "companyName",
          "CRITICAL",
          "Company name is missing",
          "Add company name"
        )
      );
    }
    if (p.getSkills() == null || p.getSkills().size() < MIN_SKILLS) {
      gaps.add(
        gap(
          "skills",
          "CRITICAL",
          "Less than " + MIN_SKILLS + " skills",
          "Add at least " + MIN_SKILLS + " relevant skills"
        )
      );
    }

    // ── HIGH ─────────────────────────────────────────────
    if (
      isBlank(p.getSummary()) ||
      (p.getSummary() != null && p.getSummary().length() < MIN_SUMMARY_CHARS)
    ) {
      gaps.add(
        gap(
          "summary",
          "HIGH",
          "Summary missing or too short (min " + MIN_SUMMARY_CHARS + " chars)",
          "Add a professional summary describing experience and focus areas"
        )
      );
    }

    // Check contact info in metadata
    var contact = extractContact(p.getMetadata());
    if (isBlank(contact.get("email"))) {
      gaps.add(
        gap("contact.email", "HIGH", "Email is missing", "Add contact email")
      );
    }

    // ── MEDIUM ───────────────────────────────────────────
    if (isBlank(contact.get("phone"))) {
      gaps.add(
        gap(
          "contact.phone",
          "MEDIUM",
          "Phone number missing",
          "Add phone number"
        )
      );
    }
    if (isBlank(contact.get("location"))) {
      gaps.add(
        gap(
          "contact.location",
          "MEDIUM",
          "Location missing",
          "Add city/country"
        )
      );
    }
    if (p.getYearsOfExperience() == null && isPerson) {
      gaps.add(
        gap(
          "yearsOfExperience",
          "MEDIUM",
          "Experience not specified",
          "Add years of experience"
        )
      );
    }
    if (isBlank(p.getCurrentRole()) && isPerson) {
      gaps.add(
        gap(
          "currentRole",
          "MEDIUM",
          "Current role not specified",
          "Add current job title"
        )
      );
    }
    if (isBlank(p.getSeniority()) && isPerson) {
      gaps.add(
        gap(
          "seniority",
          "MEDIUM",
          "Seniority level not specified",
          "Add JUNIOR/MID/SENIOR/LEAD/PRINCIPAL"
        )
      );
    }

    var suggestions = buildSuggestions(gaps);
    int score = calculateScore(gaps);
    boolean complete = gaps
      .stream()
      .noneMatch(g -> "CRITICAL".equals(g.severity()));

    log.debug(
      "Data quality: provider={}, score={}, gaps={}",
      p.getId(),
      score,
      gaps.size()
    );
    return new DataQualityResult(complete, score, gaps, suggestions);
  }

  @Override
  public DataQualityResult assess(ProjectOffer o) {
    var gaps = new ArrayList<DataQualityResult.Gap>();

    // ── CRITICAL ─────────────────────────────────────────
    if (isBlank(o.getTitle())) {
      gaps.add(
        gap("title", "CRITICAL", "Title is missing", "Add a project title")
      );
    }

    // ── HIGH ─────────────────────────────────────────────
    if (
      isBlank(o.getDescription()) ||
      o.getDescription().length() < MIN_DESCRIPTION_CHARS
    ) {
      gaps.add(
        gap(
          "description",
          "HIGH",
          "Description missing or too short (min " +
            MIN_DESCRIPTION_CHARS +
            " chars)",
          "Add a detailed project description"
        )
      );
    }

    // Check requirements JSON for skills
    if (isBlank(o.getRequirements())) {
      gaps.add(
        gap(
          "requirements",
          "HIGH",
          "No skill requirements specified",
          "Add required skills in requirements JSON field"
        )
      );
    }

    // ── MEDIUM ───────────────────────────────────────────
    if (o.getDeadline() == null) {
      gaps.add(
        gap(
          "deadline",
          "MEDIUM",
          "No deadline specified",
          "Add project deadline"
        )
      );
    }

    var suggestions = buildSuggestions(gaps);
    int score = calculateScore(gaps);
    boolean complete = gaps
      .stream()
      .noneMatch(g -> "CRITICAL".equals(g.severity()));

    log.debug(
      "Data quality: offer={}, score={}, gaps={}",
      o.getId(),
      score,
      gaps.size()
    );
    return new DataQualityResult(complete, score, gaps, suggestions);
  }

  // ─── Helpers ───────────────────────────────────────────

  @SuppressWarnings("unchecked")
  private Map<String, String> extractContact(String metadata) {
    var result = new HashMap<String, String>();
    if (metadata == null || metadata.isBlank()) return result;
    try {
      var node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
        metadata
      );
      var contact = node.get("contact");
      if (contact != null) {
        if (contact.has("email")) result.put(
          "email",
          contact.get("email").asText()
        );
        if (contact.has("phone")) result.put(
          "phone",
          contact.get("phone").asText()
        );
        if (contact.has("location")) result.put(
          "location",
          contact.get("location").asText()
        );
      }
    } catch (Exception e) {
      log.debug(
        "Failed to parse contact metadata from JSON: {}",
        e.getMessage()
      );
    }
    return result;
  }

  private List<String> buildSuggestions(List<DataQualityResult.Gap> gaps) {
    return gaps
      .stream()
      .map(DataQualityResult.Gap::suggestion)
      .distinct()
      .toList();
  }

  private int calculateScore(List<DataQualityResult.Gap> gaps) {
    if (gaps.isEmpty()) return 100;
    int penalty = 0;
    for (var g : gaps) {
      penalty += switch (g.severity()) {
        case "CRITICAL" -> 30;
        case "HIGH" -> 15;
        default -> 5;
      };
    }
    return Math.max(0, 100 - penalty);
  }

  private DataQualityResult.Gap gap(
    String field,
    String severity,
    String desc,
    String suggestion
  ) {
    return new DataQualityResult.Gap(field, severity, desc, suggestion);
  }

  private boolean isBlank(String s) {
    return s == null || s.isBlank();
  }
}
