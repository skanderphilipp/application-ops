// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.ExtractionService;
import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.StructuredArtifact;
import bentech.app.applicationops.core.domain.enums.ArtifactType;
import bentech.app.applicationops.core.repository.ProjectOfferRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Befüllt StructuredArtifact-Sektionen mit AI-generierten Inhalten.
 * Nutzt ExtractionService für Drafting, speichert via ArtifactService.
 *
 * <p>Wichtig: AI draftet nur — die Engine validiert und der Human reviewed.
 * Spring AI Process Guard Prinzip.
 *
 * <p>Der Projekt-Titel wird aus dem zugehörigen {@link ProjectOffer} geladen,
 * sodass alle generierten Artefakte den korrekten Projekt-Kontext referenzieren.
 *
 */
@Service
@org.springframework.boot.autoconfigure.condition.ConditionalOnBean(
  ExtractionService.class
)
@Transactional
public class ArtifactDraftingService {

  private static final Logger log = LoggerFactory.getLogger(
    ArtifactDraftingService.class
  );
  private final ArtifactService artifactService;
  private final ExtractionService extractionService;
  private final CaseService caseService;
  private final ProviderProfileService profileService;
  private final ProjectOfferRepository projectOfferRepository;

  public ArtifactDraftingService(
    ArtifactService artifactService,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) ExtractionService extractionService,
    CaseService caseService,
    ProviderProfileService profileService,
    ProjectOfferRepository projectOfferRepository
  ) {
    this.artifactService = artifactService;
    this.extractionService = extractionService;
    this.caseService = caseService;
    this.profileService = profileService;
    this.projectOfferRepository = projectOfferRepository;
  }

  /**
   * Erstellt ein vollständiges, tailored CV als StructuredArtifact.
   *
   * <p>Flow:
   * <ol>
   *   <li>Case + ProviderProfile laden</li>
   *   <li>Projekttitel aus ProjectOffer laden</li>
   *   <li>CV-Grundstruktur als JSON anlegen</li>
   *   <li>Summary-Sektion via AI draften</li>
   *   <li>Skills-Sektion aus ProviderProfile.skills + Ontologie-Normalisierung</li>
   *   <li>Experience-Sektion via AI draften (nur belegte Projekte)</li>
   *   <li>Als StructuredArtifact speichern (Status: DRAFT)</li>
   * </ol>
   */
  public StructuredArtifact draftCv(UUID caseId) {
    var c = caseService
      .findById(caseId)
      .orElseThrow(() ->
        new IllegalArgumentException("Case not found: " + caseId)
      );
    if (c.getProviderProfileId() == null) {
      throw new IllegalStateException(
        "Case has no provider assigned: " + caseId
      );
    }

    var provider = profileService
      .findById(c.getProviderProfileId())
      .orElseThrow(() -> new IllegalArgumentException("Provider not found"));

    // Load project title from ProjectOffer
    String projectTitle = loadProjectTitle(c.getProjectOfferId());

    log.info(
      "Drafting CV: caseId={}, providerId={}, project='{}'",
      caseId,
      provider.getId(),
      projectTitle
    );

    // CV-Struktur als JSON aufbauen

    // AI-generierte Summary
    String summary = extractionService.generatePositioning(
      projectTitle,
      provider.getSummary() != null ? provider.getSummary() : "",
      provider.getType().name(),
      provider.getSkills() != null ? provider.getSkills() : List.of(),
      provider.getYearsOfExperience() != null
        ? provider.getYearsOfExperience()
        : 0,
      c.getMatchScore() != null ? c.getMatchScore() : 0.5
    );

    // CV-JSON aufbauen
    String cvJson = buildCvJson(provider, summary, projectTitle);

    // Als StructuredArtifact speichern
    var artifact = artifactService.create(
      ArtifactType.CV,
      "case",
      caseId,
      cvJson
    );
    artifactService.validate(artifact.getId());

    log.info(
      "CV drafted: artifactId={}, version={}",
      artifact.getId(),
      artifact.getVersion()
    );
    return artifact;
  }

  /**
   * Erstellt ein Company Profile / Capability Statement als StructuredArtifact.
   */
  public StructuredArtifact draftCompanyProfile(UUID caseId) {
    var c = caseService
      .findById(caseId)
      .orElseThrow(() ->
        new IllegalArgumentException("Case not found: " + caseId)
      );
    if (c.getProviderProfileId() == null) {
      throw new IllegalStateException(
        "Case has no provider assigned: " + caseId
      );
    }

    var provider = profileService
      .findById(c.getProviderProfileId())
      .orElseThrow(() -> new IllegalArgumentException("Provider not found"));

    String projectTitle = loadProjectTitle(c.getProjectOfferId());

    log.info(
      "Drafting company profile: caseId={}, providerId={}, project='{}'",
      caseId,
      provider.getId(),
      projectTitle
    );

    String summary = extractionService.generatePositioning(
      projectTitle,
      provider.getSummary() != null ? provider.getSummary() : "",
      provider.getType().name(),
      provider.getServiceCategories() != null
        ? provider.getServiceCategories()
        : List.of(),
      provider.getTeamSize() != null ? provider.getTeamSize() : 0,
      c.getMatchScore() != null ? c.getMatchScore() : 0.5
    );

    String profileJson = buildCompanyProfileJson(
      provider,
      summary,
      projectTitle
    );

    var artifact = artifactService.create(
      ArtifactType.COMPANY_PROFILE,
      "case",
      caseId,
      profileJson
    );
    artifactService.validate(artifact.getId());

    log.info("Company profile drafted: artifactId={}", artifact.getId());
    return artifact;
  }

  // ─── ProjectOffer title resolution ────────────────────

  private String loadProjectTitle(UUID projectOfferId) {
    if (projectOfferId == null) {
      return "Project";
    }
    return projectOfferRepository
      .findById(projectOfferId)
      .map(ProjectOffer::getTitle)
      .orElse("Project");
  }

  // ─── JSON builders ─────────────────────────────────────

  private String buildCvJson(
    ProviderProfile p,
    String summary,
    String projectTitle
  ) {
    return String.format(
      """
      {
        "headline": "%s",
        "summary": %s,
        "skills": %s,
        "experience": [],
        "projects": [],
        "certifications": %s,
        "tailoring": {
          "projectTitle": "%s",
          "rationale": %s
        }
      }
      """,
      p.getFullName() != null ? escapeJson(p.getFullName()) : "",
      escapeJson(summary),
      p.getSkills() != null ? toJsonArray(p.getSkills()) : "[]",
      p.getCertifications() != null ? toJsonArray(p.getCertifications()) : "[]",
      escapeJson(projectTitle),
      escapeJson(summary)
    );
  }

  private String buildCompanyProfileJson(
    ProviderProfile p,
    String summary,
    String projectTitle
  ) {
    return String.format(
      """
      {
        "companyName": "%s",
        "projectTitle": "%s",
        "description": %s,
        "serviceCategories": %s,
        "industries": %s,
        "teamSize": %d,
        "valueProposition": %s
      }
      """,
      p.getCompanyName() != null ? escapeJson(p.getCompanyName()) : "",
      escapeJson(projectTitle),
      escapeJson(
        p.getCompanyDescription() != null ? p.getCompanyDescription() : ""
      ),
      p.getServiceCategories() != null
        ? toJsonArray(p.getServiceCategories())
        : "[]",
      p.getIndustries() != null ? toJsonArray(p.getIndustries()) : "[]",
      p.getTeamSize() != null ? p.getTeamSize() : 0,
      escapeJson(summary)
    );
  }

  private String toJsonArray(List<String> items) {
    var sb = new StringBuilder("[");
    for (int i = 0; i < items.size(); i++) {
      if (i > 0) sb.append(", ");
      sb.append("\"")
        .append(escapeJson(items.get(i)))
        .append("\"");
    }
    sb.append("]");
    return sb.toString();
  }

  private String escapeJson(String s) {
    if (s == null) return "";
    return s
      .replace("\\", "\\\\")
      .replace("\"", "\\\"")
      .replace("\n", "\\n")
      .replace("\r", "\\r")
      .replace("\t", "\\t");
  }
}
