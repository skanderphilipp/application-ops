// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import bentech.app.applicationops.api.config.RateLimit;
import bentech.app.applicationops.api.dto.RequestDtos.AssertSkillRequest;
import bentech.app.applicationops.api.dto.RequestDtos.CreateEvidenceRequest;
import bentech.app.applicationops.core.domain.EvidenceItem;
import bentech.app.applicationops.core.domain.SkillEvidence;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import bentech.app.applicationops.core.domain.enums.SkillRecency;
import bentech.app.applicationops.core.domain.enums.SkillStrength;
import bentech.app.applicationops.core.service.CvDocumentParser;
import bentech.app.applicationops.core.service.EvidenceService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST API for evidence items, skill assertions, and CV document parsing.
 * All request bodies use validated DTOs.
 *
 */
@RestController
@RequestMapping("/api/v1")
public class EvidenceController {

  private final EvidenceService evidenceService;

  @Autowired(required = false)
  private CvDocumentParser cvDocumentParser;

  public EvidenceController(EvidenceService evidenceService) {
    this.evidenceService = evidenceService;
  }

  @PostMapping("/providers/{providerId}/evidence")
  public ResponseEntity<EvidenceItem> createEvidence(
    @PathVariable UUID providerId,
    @Valid @RequestBody CreateEvidenceRequest body
  ) {
    EvidenceType type =
      body.evidenceType() != null
        ? EvidenceType.valueOf(body.evidenceType())
        : EvidenceType.PROJECT_REPORT;
    Double confidence = body.confidence() != null ? body.confidence() : 1.0;
    List<String> skillIds =
      body.skillConceptIds() != null ? body.skillConceptIds() : List.of();

    return ResponseEntity.ok(
      evidenceService.createEvidence(
        providerId,
        type,
        body.title(),
        body.description(),
        skillIds,
        confidence
      )
    );
  }

  @GetMapping("/providers/{providerId}/evidence")
  public ResponseEntity<List<EvidenceItem>> listEvidence(
    @PathVariable UUID providerId
  ) {
    return ResponseEntity.ok(evidenceService.findByProvider(providerId));
  }

  @PostMapping("/providers/{providerId}/skills")
  public ResponseEntity<SkillEvidence> assertSkill(
    @PathVariable UUID providerId,
    @Valid @RequestBody AssertSkillRequest body
  ) {
    SkillStrength strength =
      body.strength() != null
        ? SkillStrength.valueOf(body.strength())
        : SkillStrength.STRONG;
    SkillRecency recency =
      body.recency() != null
        ? SkillRecency.valueOf(body.recency())
        : SkillRecency.CURRENT;
    List<UUID> evidenceIds =
      body.evidenceItemIds() != null
        ? body.evidenceItemIds().stream().map(UUID::fromString).toList()
        : List.of();
    Double confidence = body.confidence() != null ? body.confidence() : 1.0;

    return ResponseEntity.ok(
      evidenceService.assertSkill(
        providerId,
        body.skillConceptId(),
        strength,
        recency,
        evidenceIds,
        confidence
      )
    );
  }

  @GetMapping("/providers/{providerId}/skills")
  public ResponseEntity<List<SkillEvidence>> listSkills(
    @PathVariable UUID providerId
  ) {
    return ResponseEntity.ok(evidenceService.findSkillsByProvider(providerId));
  }

  // ─── CV Document Parsing ────────────────────────────────

  @RateLimit(capacity = 10, refillPerMinute = 5, key = "parse:document")
  @PostMapping("/providers/{providerId}/parse-document/{sourceDocumentId}")
  public ResponseEntity<Map<String, Object>> parseProviderDocument(
    @PathVariable UUID providerId,
    @PathVariable UUID sourceDocumentId
  ) {
    if (cvDocumentParser == null) {
      return ResponseEntity.badRequest().body(
        Map.of("error", "CvDocumentParser not available")
      );
    }
    try {
      var result = cvDocumentParser.parseProviderDocument(
        providerId,
        sourceDocumentId
      );
      return ResponseEntity.ok(
        Map.of(
          "profileId",
          result.profileId(),
          "skillsCount",
          result.skillsCount(),
          "evidenceCreated",
          result.evidenceCreated(),
          "status",
          "EXTRACTED"
        )
      );
    } catch (Exception e) {
      return ResponseEntity.internalServerError().body(
        Map.of("error", e.getMessage())
      );
    }
  }
}
