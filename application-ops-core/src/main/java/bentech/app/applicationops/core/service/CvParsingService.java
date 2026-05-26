// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.CvParsingException;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Parses CV JSON data into ProviderProfile + EvidenceItems.
 * Domain logic moved here from MCP tool layer (DDD fix).
 *
 */
@Service
public class CvParsingService {

  private static final Logger log = LoggerFactory.getLogger(
    CvParsingService.class
  );
  private final ObjectMapper mapper = new ObjectMapper();
  private final ProviderProfileService profileService;
  private final EvidenceService evidenceService;

  public CvParsingService(
    ProviderProfileService profileService,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) EvidenceService evidenceService
  ) {
    this.profileService = profileService;
    this.evidenceService = evidenceService;
  }

  /**
   * Parse CV data and create ProviderProfile + EvidenceItems in one transaction.
   */
  public CvParseResult parse(
    String fullName,
    String cvText,
    String skillsJson,
    String contactJson,
    String experienceJson,
    String educationJson
  ) {
    List<String> skillList = parseSkillList(skillsJson);
    String contact = contactJson != null ? contactJson : "{}";

    var profile = profileService.create(
      new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setFullName(fullName)
        .setSkills(skillList)
        .setMetadata("{\"contact\":" + contact + ",\"source\":\"cv_parse\"}")
        .setSummary(cvText.length() > 800 ? cvText.substring(0, 800) : cvText)
    );

    int evidenceCount = createEvidenceItems(
      profile.getId(),
      experienceJson,
      educationJson
    );

    log.info(
      "CV parsed: profileId={}, skills={}, evidence={}",
      profile.getId(),
      skillList.size(),
      evidenceCount
    );
    return new CvParseResult(
      profile.getId().toString(),
      skillList.size(),
      evidenceCount
    );
  }

  @SuppressWarnings("unchecked")
  private List<String> parseSkillList(String skills) {
    if (skills == null) return List.of();
    try {
      if (skills.contains("[")) {
        return mapper.readValue(skills, List.class);
      }
    } catch (Exception e) {
      log.warn(
        "Failed to parse skill list as JSON, falling back to comma-split: {}",
        e.getMessage()
      );
      if (e instanceof java.io.IOException && skills.contains("[")) {
        throw new CvParsingException(
          "Failed to parse skills JSON: " + e.getMessage(),
          e
        );
      }
    }
    return List.of(skills.split(",\\s*"));
  }

  @SuppressWarnings("unchecked")
  private int createEvidenceItems(
    UUID profileId,
    String experienceJson,
    String educationJson
  ) {
    if (evidenceService == null) return 0;
    int count = 0;
    try {
      if (experienceJson != null && !experienceJson.isBlank()) {
        for (var e : mapper.readValue(experienceJson, List.class)) {
          var em = (Map<String, String>) e;
          evidenceService.createEvidence(
            profileId,
            EvidenceType.EMPLOYMENT,
            em.getOrDefault("title", em.get("company")),
            em.getOrDefault("description", ""),
            List.of(),
            1.0
          );
          count++;
        }
      }
      if (educationJson != null && !educationJson.isBlank()) {
        for (var e : mapper.readValue(educationJson, List.class)) {
          var em = (Map<String, String>) e;
          evidenceService.createEvidence(
            profileId,
            EvidenceType.EDUCATION,
            em.get("degree") + " — " + em.get("institution"),
            em.getOrDefault("details", ""),
            List.of(),
            1.0
          );
          count++;
        }
      }
    } catch (Exception e) {
      log.warn("Failed to create evidence items: {}", e.getMessage());
    }
    return count;
  }

  public record CvParseResult(
    String profileId,
    int skillsCount,
    int evidenceCreated
  ) {}
}
