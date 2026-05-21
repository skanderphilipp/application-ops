// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.mcp;

import bentech.app.applicationops.core.ai.SkillExtractionService;
import bentech.app.applicationops.core.domain.FeedbackItem;
import bentech.app.applicationops.core.domain.enums.ArtifactType;
import bentech.app.applicationops.core.service.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ExtendedMcpTools {

  private static final Logger log = LoggerFactory.getLogger(
    ExtendedMcpTools.class
  );
  private final SkillExtractionService skillExtraction;
  private final ArtifactService artifactService;
  private final CaseService caseService;
  private final ProviderProfileService profileService;
  private final ProjectOfferService offerService;
  private final FeedbackService feedbackService;
  private final DataQualityService dataQualityService;

  public ExtendedMcpTools(
    @Autowired(required = false) SkillExtractionService se,
    @Autowired(required = false) ArtifactService as,
    CaseService cs,
    @Autowired(required = false) ProviderProfileService ps,
    @Autowired(required = false) ProjectOfferService os,
    @Autowired(required = false) FeedbackService fs,
    @Autowired(required = false) DataQualityService dqs
  ) {
    this.skillExtraction = se;
    this.artifactService = as;
    this.caseService = cs;
    this.profileService = ps;
    this.offerService = os;
    this.feedbackService = fs;
    this.dataQualityService = dqs;
  }

  @McpTool(description = "Extract skills from free text via AI")
  public Map<String, Object> extractSkills(
    @McpToolParam(description = "Free text") String text
  ) {
    if (skillExtraction == null) return Map.of(
      "error",
      "SkillExtractionService not available"
    );
    var skills = skillExtraction.extract(text);
    return Map.of(
      "skills",
      skills
        .stream()
        .map(s ->
          Map.of(
            "name",
            s.name(),
            "category",
            s.category(),
            "strength",
            s.strength(),
            "confidence",
            s.confidence()
          )
        )
        .toList(),
      "count",
      skills.size()
    );
  }

  @McpTool(description = "Draft company profile artifact")
  public Map<String, Object> draftCompanyProfile(
    @McpToolParam(description = "Case UUID") String caseId
  ) {
    if (artifactService == null) return Map.of(
      "error",
      "ArtifactService not available"
    );
    var a = artifactService.create(
      ArtifactType.COMPANY_PROFILE,
      "case",
      UUID.fromString(caseId),
      "{\"companyName\":\"Company\",\"description\":\"Enterprise solutions.\",\"serviceCategories\":[\"Dev\"],\"industries\":[\"Tech\"],\"teamSize\":10,\"valueProposition\":\"Reliable\"}"
    );
    artifactService.validate(a.getId());
    return Map.of(
      "artifactId",
      a.getId().toString(),
      "status",
      a.getStatus().name()
    );
  }

  @McpTool(description = "Draft proposal artifact")
  public Map<String, Object> draftProposal(
    @McpToolParam(description = "Case UUID") String caseId
  ) {
    if (artifactService == null || profileService == null) return Map.of(
      "error",
      "Service not available"
    );
    var c = caseService.findById(UUID.fromString(caseId)).orElse(null);
    if (c == null) return Map.of("error", "Case not found");
    var p = profileService.findById(c.getProviderProfileId()).orElse(null);
    if (p == null) return Map.of("error", "Provider not found");
    String name =
      p.getFullName() != null ? p.getFullName() : p.getCompanyName();
    String summary = p.getSummary() != null ? p.getSummary() : "";
    if (summary.length() < 50) summary += " — delivers quality solutions.";
    var sections =
      p.getServiceCategories() != null
        ? p.getServiceCategories()
        : List.of("Consulting");
    var a = artifactService.draftProposalFromProvider(
      UUID.fromString(caseId),
      p.getId(),
      name,
      "Project",
      summary,
      sections,
      "{\"currency\":\"EUR\",\"amount\":0,\"type\":\"fixed\"}",
      "TBD"
    );
    return Map.of(
      "artifactId",
      a.getId().toString(),
      "status",
      a.getStatus().name()
    );
  }

  @McpTool(description = "Record feedback for a closed case")
  public Map<String, Object> recordFeedback(
    @McpToolParam(description = "Case UUID") String cid,
    @McpToolParam(description = "Outcome") String outcome,
    @McpToolParam(description = "Reason") String reason,
    @McpToolParam(description = "Missing skills") String missing,
    @McpToolParam(description = "Overclaimed skills") String over,
    @McpToolParam(description = "Rating 1-5") Double rating,
    @McpToolParam(description = "Comment") String comment
  ) {
    if (feedbackService == null) return Map.of(
      "error",
      "FeedbackService not available"
    );
    var fb = new FeedbackItem()
      .setCaseId(UUID.fromString(cid))
      .setOutcome(outcome != null ? outcome : "LOST")
      .setPrimaryReason(reason)
      .setRating(rating != null ? rating.intValue() : null)
      .setComment(comment);
    if (missing != null && !missing.isBlank()) fb.setMissingSkills(
      List.of(missing.split(",\\s*"))
    );
    if (over != null && !over.isBlank()) fb.setOverclaimedSkills(
      List.of(over.split(",\\s*"))
    );
    var saved = feedbackService.store(fb);
    return Map.of(
      "feedbackId",
      saved.getId().toString(),
      "insights",
      feedbackService.analyze(saved),
      "status",
      "RECORDED"
    );
  }

  @McpTool(
    description = "Check data quality completeness of a provider or offer"
  )
  public Map<String, Object> checkDataQuality(
    @McpToolParam(description = "Entity ID") String id,
    @McpToolParam(description = "Type: provider or offer") String type
  ) {
    if (dataQualityService == null) return Map.of(
      "error",
      "DataQualityService not available"
    );
    if ("offer".equals(type)) {
      var o = offerService.findById(UUID.fromString(id)).orElse(null);
      if (o == null) return Map.of("error", "Offer not found");
      var r = dataQualityService.assess(o);
      return Map.of(
        "score",
        r.score(),
        "isComplete",
        r.isComplete(),
        "gaps",
        r.gaps(),
        "suggestions",
        r.suggestions()
      );
    } else {
      var p = profileService.findById(UUID.fromString(id)).orElse(null);
      if (p == null) return Map.of("error", "Provider not found");
      var r = dataQualityService.assess(p);
      return Map.of(
        "score",
        r.score(),
        "isComplete",
        r.isComplete(),
        "gaps",
        r.gaps(),
        "suggestions",
        r.suggestions()
      );
    }
  }
}
