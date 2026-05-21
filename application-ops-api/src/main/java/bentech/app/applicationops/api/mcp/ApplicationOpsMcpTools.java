// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.mcp;

import bentech.app.applicationops.core.domain.*;
import bentech.app.applicationops.core.domain.enums.*;
import bentech.app.applicationops.core.service.*;
import bentech.app.applicationops.core.workflow.WorkflowEngine;
import java.util.*;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * MCP Tool Layer — Presentation-only.
 * Jedes Tool delegiert an Domain-Services. Keine Business-Logik hier.
 *
 */
@Component
public class ApplicationOpsMcpTools {

  private final MatchingService matchingService;
  private final CaseService caseService;
  private final ProviderProfileService profileService;
  private final ProjectOfferService offerService;
  private final WorkflowEngine workflowEngine;
  private final ArtifactService artifactService;
  private final EvidenceService evidenceService;

  @Autowired(required = false)
  private CvParsingService cvParsingService;

  @Autowired(required = false)
  private CvDocumentParser cvDocumentParser;

  public ApplicationOpsMcpTools(
    MatchingService ms,
    CaseService cs,
    ProviderProfileService ps,
    ProjectOfferService os,
    WorkflowEngine we,
    @Autowired(required = false) ArtifactService as,
    @Autowired(required = false) EvidenceService es
  ) {
    this.matchingService = ms;
    this.caseService = cs;
    this.profileService = ps;
    this.offerService = os;
    this.workflowEngine = we;
    this.artifactService = as;
    this.evidenceService = es;
  }

  // ─── CRUD Tools ──────────────────────────────────────────

  @McpTool(description = "Create a ProviderProfile")
  public ProviderProfile createProvider(
    @McpToolParam(description = "Provider type") String type,
    @McpToolParam(description = "Full name or company name") String name,
    @McpToolParam(description = "List of skills") List<String> skills,
    @McpToolParam(description = "Summary text") String summary
  ) {
    boolean isCo =
      type.contains("COMPANY") ||
      type.contains("AGENCY") ||
      type.contains("SOLUTION");
    return profileService.create(
      new ProviderProfile()
        .setType(ProviderType.valueOf(type))
        .setFullName(isCo ? null : name)
        .setCompanyName(isCo ? name : null)
        .setSkills(skills)
        .setSummary(summary)
    );
  }

  @McpTool(description = "Create a ProjectOffer")
  public ProjectOffer createOffer(
    @McpToolParam(description = "Project title") String title,
    @McpToolParam(description = "Project description") String description
  ) {
    return offerService.create(
      new ProjectOffer()
        .setTitle(title)
        .setDescription(description)
        .setOrigin(OfferOrigin.INBOUND)
    );
  }

  @McpTool(description = "Create a Case from a ProjectOffer")
  public Case createCase(
    @McpToolParam(description = "ProjectOffer UUID") String oid,
    @McpToolParam(description = "Case type") String ct
  ) {
    return caseService.createFromOffer(
      UUID.fromString(oid),
      ct != null ? CaseType.valueOf(ct) : CaseType.APPLICATION
    );
  }

  @McpTool(description = "List all providers")
  public List<ProviderProfile> listProviders() {
    return profileService.findAll();
  }

  @McpTool(description = "List all offers")
  public List<ProjectOffer> listOffers() {
    return offerService.findAll();
  }

  @McpTool(description = "List all cases")
  public List<Case> listCases() {
    return caseService.findAll();
  }

  // ─── Matching Tools ──────────────────────────────────────

  @McpTool(description = "Run matching via pgvector + ontology normalization")
  public Map<String, Object> matchProviders(
    @McpToolParam(description = "Case UUID") String cid,
    @McpToolParam(description = "Required skills") List<String> skills
  ) {
    var r = matchingService.match(
      UUID.fromString(cid),
      String.join(" ", skills),
      skills,
      5
    );
    return Map.of(
      "returnedResults",
      r.getReturnedResults(),
      "totalEvaluated",
      r.getTotalCandidates()
    );
  }

  @McpTool(description = "Complete matching and assign provider")
  public Case completeMatching(
    @McpToolParam(description = "Case UUID") String cid,
    @McpToolParam(description = "Match score") Double s,
    @McpToolParam(description = "Provider UUID") String pid
  ) {
    return caseService.completeMatching(
      UUID.fromString(cid),
      s,
      UUID.fromString(pid)
    );
  }

  // ─── Parse CV ────────────────────────────────────────────

  @McpTool(
    description = "Parse CV text → ProviderProfile + EvidenceItems in ONE call"
  )
  public Map<String, Object> parseCv(
    @McpToolParam(description = "Full name") String fullName,
    @McpToolParam(description = "CV text") String cvText,
    @McpToolParam(description = "Skills (comma-separated)") String skills,
    @McpToolParam(description = "Contact JSON") String contact,
    @McpToolParam(description = "Experience JSON") String experience,
    @McpToolParam(description = "Education JSON") String education
  ) {
    if (cvParsingService == null) return Map.of(
      "error",
      "CvParsingService not available"
    );
    try {
      var result = cvParsingService.parse(
        fullName,
        cvText,
        skills,
        contact,
        experience,
        education
      );
      return Map.of(
        "profileId",
        result.profileId(),
        "skillsCount",
        result.skillsCount(),
        "evidenceCreated",
        result.evidenceCreated(),
        "status",
        "PARSED"
      );
    } catch (Exception e) {
      return Map.of("error", e.getMessage());
    }
  }

  // ─── Parse Provider Document (AI-powered CV extraction) ─

  @McpTool(
    description = "Parse a docling-processed CV SourceDocument into structured ProviderProfile + EvidenceItems via AI. Reads the already-extracted markdown from SourceDocument.rawText, extracts skills/experience/education/contact, and creates structured evidence. Requires the SourceDocument to have extractionStatus=PARSED (already processed by docling)."
  )
  public Map<String, Object> parseProviderDocument(
    @McpToolParam(
      description = "Provider UUID (existing or new)"
    ) String providerId,
    @McpToolParam(
      description = "SourceDocument UUID (must have extractionStatus=PARSED from docling)"
    ) String sourceDocumentId
  ) {
    if (cvDocumentParser == null) return Map.of(
      "error",
      "CvDocumentParser not available — AI client or CvParsingService not configured"
    );
    try {
      var result = cvDocumentParser.parseProviderDocument(
        UUID.fromString(providerId),
        UUID.fromString(sourceDocumentId)
      );
      return Map.of(
        "profileId",
        result.profileId(),
        "skillsCount",
        result.skillsCount(),
        "evidenceCreated",
        result.evidenceCreated(),
        "status",
        "EXTRACTED"
      );
    } catch (Exception e) {
      return Map.of("error", e.getMessage());
    }
  }

  private static final Logger parseLog = LoggerFactory.getLogger(
    ApplicationOpsMcpTools.class
  );

  @SuppressWarnings("unchecked")
  private List<String> parseJson(String j) {
    try {
      return new com.fasterxml.jackson.databind.ObjectMapper().readValue(
        j,
        List.class
      );
    } catch (Exception e) {
      parseLog.warn("Failed to parse JSON string: {}", e.getMessage());
      return List.of();
    }
  }

  // ─── CV Drafting (delegiert an ArtifactService) ──────────

  @McpTool(
    description = "Generate a structured CV artifact from provider profile + evidence items"
  )
  public Map<String, Object> draftCv(
    @McpToolParam(description = "Case UUID") String caseId
  ) {
    if (artifactService == null) return Map.of(
      "error",
      "ArtifactService not available"
    );
    var c = caseService.findById(UUID.fromString(caseId)).orElse(null);
    if (c == null || c.getProviderProfileId() == null) return Map.of(
      "error",
      "Case or provider missing"
    );
    var p = profileService.findById(c.getProviderProfileId()).orElse(null);
    if (p == null) return Map.of("error", "Provider not found");

    String name =
      p.getFullName() != null ? p.getFullName() : p.getCompanyName();

    // Evidence→CV Transformation — Business-Logik in ArtifactService
    String experienceJson = "[]";
    String projectsJson = "[]";
    List<String> certs =
      p.getCertifications() != null
        ? new ArrayList<>(p.getCertifications())
        : new ArrayList<>();

    if (evidenceService != null) {
      var evidenceList = evidenceService.findByProvider(p.getId());
      experienceJson = artifactService.buildExperienceJson(evidenceList);
      projectsJson = artifactService.buildProjectsJson(evidenceList);
      certs = artifactService.collectCertifications(evidenceList, certs);
    }

    var a = artifactService.draftCvFromProvider(
      UUID.fromString(caseId),
      p.getId(),
      name,
      p.getSummary(),
      p.getSkills(),
      certs,
      experienceJson,
      projectsJson
    );

    return Map.of(
      "artifactId",
      a.getId().toString(),
      "artifactType",
      a.getArtifactType().name(),
      "version",
      a.getVersion(),
      "status",
      a.getStatus().name(),
      "data",
      a.getData()
    );
  }

  // ─── Workflow Tools ──────────────────────────────────────

  @McpTool(description = "Check if case is ready for submission")
  public Map<String, Object> checkReadiness(
    @McpToolParam(description = "Case UUID") String caseId
  ) {
    var r = workflowEngine.checkReadiness(UUID.fromString(caseId), null, null);
    return Map.of(
      "ready",
      r.ready(),
      "percent",
      r.readinessPercent(),
      "outstanding",
      r.outstandingRequirements()
    );
  }

  @McpTool(description = "Submit case for human review")
  public Case submitForReview(
    @McpToolParam(description = "Case UUID") String caseId
  ) {
    return caseService.submitForReview(UUID.fromString(caseId));
  }

  @McpTool(description = "Approve case after review")
  public Case approve(@McpToolParam(description = "Case UUID") String caseId) {
    return caseService.approve(UUID.fromString(caseId));
  }

  @McpTool(description = "Submit case (final)")
  public Case submit(@McpToolParam(description = "Case UUID") String caseId) {
    return caseService.submit(UUID.fromString(caseId));
  }

  @McpTool(description = "Mark case as WON")
  public Case markWon(@McpToolParam(description = "Case UUID") String caseId) {
    return caseService.markWon(UUID.fromString(caseId));
  }

  @McpTool(description = "Mark case as LOST")
  public Case markLost(@McpToolParam(description = "Case UUID") String caseId) {
    return caseService.markLost(UUID.fromString(caseId));
  }
}
