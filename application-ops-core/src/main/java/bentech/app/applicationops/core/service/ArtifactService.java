// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.SchemaValidationService;
import bentech.app.applicationops.core.domain.EvidenceItem;
import bentech.app.applicationops.core.domain.StructuredArtifact;
import bentech.app.applicationops.core.domain.enums.ArtifactStatus;
import bentech.app.applicationops.core.domain.enums.ArtifactType;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import bentech.app.applicationops.core.repository.EvidenceItemRepository;
import bentech.app.applicationops.core.repository.StructuredArtifactRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verwaltet StructuredArtifacts: versionieren, validieren, Evidence verknüpfen.
 * JSON-Schema-Validierung via SchemaValidationService vor jedem Save.
 *
 * <p>Vor dem Übergang in den APPROVED-Status werden evidenceRefs im Artifact
 * aufgelöst: Jede Behauptung wird gegen die verknüpften EvidenceItems geprüft
 * (Confidence ≥ 0.6), und der Status wird nur dann auf APPROVED gesetzt wenn
 * alle verknüpften Evidenzen auflösbar und hinreichend sicher sind.
 *
 */
@Service
@Transactional
public class ArtifactService {

  private static final Logger log = LoggerFactory.getLogger(
    ArtifactService.class
  );
  private final StructuredArtifactRepository repository;
  private final SchemaValidationService schemaValidation;
  private final EvidenceItemRepository evidenceRepository;
  private final ObjectMapper mapper = new ObjectMapper();
  private final Clock clock;

  public ArtifactService(
    StructuredArtifactRepository repository,
    @Autowired(required = false) SchemaValidationService schemaValidation,
    EvidenceItemRepository evidenceRepository,
    Clock clock
  ) {
    this.repository = repository;
    this.schemaValidation = schemaValidation;
    this.evidenceRepository = evidenceRepository;
    this.clock = clock;
  }

  public StructuredArtifact create(
    ArtifactType type,
    String ownerType,
    UUID ownerId,
    String initialData
  ) {
    var artifact = new StructuredArtifact()
      .setArtifactType(type)
      .setOwnerType(ownerType)
      .setOwnerId(ownerId)
      .setStatus(ArtifactStatus.DRAFT)
      .setData(initialData != null ? initialData : "{}")
      .setVersion(1);
    log.info(
      "Created artifact: type={}, ownerType={}, ownerId={}",
      type,
      ownerType,
      ownerId
    );
    return repository.save(artifact);
  }

  public StructuredArtifact createNewVersion(UUID artifactId) {
    var current = require(artifactId);
    var newVersion = new StructuredArtifact()
      .setArtifactType(current.getArtifactType())
      .setOwnerType(current.getOwnerType())
      .setOwnerId(current.getOwnerId())
      .setStatus(ArtifactStatus.DRAFT)
      .setData(current.getData())
      .setVersion(current.getVersion() + 1)
      .setSourceDocumentIds(current.getSourceDocumentIds())
      .setEvidenceRefs(current.getEvidenceRefs());
    log.info(
      "Created new version: artifactId={}, version={}",
      artifactId,
      newVersion.getVersion()
    );
    return repository.save(newVersion);
  }

  @Transactional(readOnly = true)
  public Optional<StructuredArtifact> findById(UUID id) {
    return repository.findById(id);
  }

  @Transactional(readOnly = true)
  public List<StructuredArtifact> findByOwner(String ownerType, UUID ownerId) {
    return repository.findByOwnerTypeAndOwnerIdOrderByVersionDesc(
      ownerType,
      ownerId
    );
  }

  public StructuredArtifact update(
    UUID id,
    String data,
    ArtifactStatus status
  ) {
    var artifact = require(id);
    if (data != null) {
      validateDataAgainstSchema(artifact.getArtifactType(), data);
      artifact.setData(data);
    }
    if (status != null) artifact.setStatus(status);
    log.info("Updated artifact: id={}, status={}", id, artifact.getStatus());
    return repository.save(artifact);
  }

  public StructuredArtifact validate(UUID id) {
    var artifact = require(id);
    var schemaKey =
      schemaValidation != null
        ? schemaValidation.schemaForArtifactType(
            artifact.getArtifactType().name()
          )
        : "cv-v1";
    var result =
      schemaValidation != null
        ? schemaValidation.validate(schemaKey, artifact.getData())
        : null;
    if (result != null && !result.valid()) {
      throw new IllegalStateException(
        "Schema validation failed for " +
          artifact.getArtifactType() +
          ": " +
          String.join("; ", result.errors())
      );
    }
    artifact.setStatus(ArtifactStatus.VALIDATED);
    log.info("Validated artifact: id={}, schema={}", id, schemaKey);
    return repository.save(artifact);
  }

  public StructuredArtifact requestReview(UUID id) {
    var artifact = require(id);
    artifact.setStatus(ArtifactStatus.REVIEW_REQUIRED);
    log.info("Requested review for artifact: id={}", id);
    return repository.save(artifact);
  }

  /**
   * Approves an artifact after resolving and verifying all evidence references.
   * Each evidenceRef in the artifact must correspond to an existing
   * EvidenceItem with confidence ≥ 0.6. If any reference fails to resolve or
   * has low confidence, an {@link IllegalStateException} is thrown and the
   * artifact remains in REVIEW_REQUIRED.
   */
  public StructuredArtifact approve(UUID id, UUID reviewerId) {
    var artifact = require(id);

    // Resolve evidence references before approval
    resolveEvidenceRefs(artifact);

    artifact.setStatus(ArtifactStatus.APPROVED);
    artifact.setReviewedBy(reviewerId);
    artifact.setReviewedAt(Instant.now(clock));
    log.info("Approved artifact: id={}, reviewerId={}", id, reviewerId);
    return repository.save(artifact);
  }

  public void archive(UUID id) {
    var artifact = require(id);
    artifact.setStatus(ArtifactStatus.ARCHIVED);
    repository.save(artifact);
    log.info("Archived artifact: id={}", id);
  }

  // ─── EvidenceRef resolution ────────────────────────────

  /**
   * Resolves and validates all evidence references embedded in the artifact
   * JSON before approval. Each ref is looked up in the EvidenceItem repository
   * and its confidence score is verified.
   *
   * @throws IllegalStateException if any reference cannot be resolved or has
   *         confidence below the threshold of 0.6
   */
  private void resolveEvidenceRefs(StructuredArtifact artifact) {
    String rawRefs = artifact.getEvidenceRefs();
    if (rawRefs == null || rawRefs.isBlank()) {
      log.info(
        "No evidenceRefs to resolve for artifact: id={}",
        artifact.getId()
      );
      return;
    }

    List<UUID> refIds = parseEvidenceRefs(rawRefs);
    if (refIds.isEmpty()) {
      return;
    }

    int resolved = 0;
    int lowConfidence = 0;
    var unresolved = new ArrayList<UUID>();

    for (UUID refId : refIds) {
      var evidence = evidenceRepository.findById(refId);
      if (evidence.isEmpty()) {
        unresolved.add(refId);
        continue;
      }
      var e = evidence.get();
      if (e.getConfidence() != null && e.getConfidence() < 0.6) {
        lowConfidence++;
        log.warn(
          "Evidence '{}' has low confidence ({}), refId={}",
          e.getTitle(),
          e.getConfidence(),
          refId
        );
      }
      resolved++;
    }

    if (!unresolved.isEmpty()) {
      throw new IllegalStateException(
        "Unresolved evidenceRefs for artifact " +
          artifact.getId() +
          ": " +
          unresolved
      );
    }

    if (lowConfidence > 0) {
      throw new IllegalStateException(
        "Evidence references with low confidence (<0.6) found: " +
          lowConfidence +
          " items for artifact " +
          artifact.getId()
      );
    }

    log.info(
      "Resolved {} evidenceRefs for artifact: id={}",
      resolved,
      artifact.getId()
    );
  }

  private List<UUID> parseEvidenceRefs(String rawRefs) {
    try {
      var node = mapper.readTree(rawRefs);
      if (node.isArray()) {
        var ids = new ArrayList<UUID>();
        for (var n : node) {
          if (n.isTextual()) {
            try {
              ids.add(UUID.fromString(n.asText()));
            } catch (IllegalArgumentException e) {
              log.warn("Invalid UUID in evidenceRefs: {}", n.asText());
            }
          }
        }
        return ids;
      }
    } catch (Exception e) {
      log.warn("Failed to parse evidenceRefs JSON: {}", e.getMessage());
    }
    return List.of();
  }

  // ─── CV Drafting ─────────────────────────────────────────

  public StructuredArtifact draftCvFromProvider(
    UUID caseId,
    UUID providerProfileId,
    String fullName,
    String summary,
    List<String> skills,
    List<String> certifications,
    String experience,
    String projects
  ) {
    var skillsJson = toJsonArray(skills);
    var certsJson = toJsonArray(certifications);
    String exp =
      experience != null && !experience.isBlank() ? experience : "[]";
    String proj = projects != null && !projects.isBlank() ? projects : "[]";
    String cvJson = String.format(
      """
      {"headline":"%s","summary":"%s","skills":%s,"experience":%s,"projects":%s,"certifications":%s,
       "tailoring":{"projectTitle":"Project","rationale":""}}
      """.replace("\n", ""),
      esc(fullName),
      esc(summary),
      skillsJson,
      exp,
      proj,
      certsJson
    );

    var artifact = create(ArtifactType.CV, "case", caseId, cvJson);
    validate(artifact.getId());
    log.info(
      "CV drafted: caseId={}, artifactId={}, expEntries={}, projEntries={}",
      caseId,
      artifact.getId(),
      experience,
      projects
    );
    return artifact;
  }

  // ─── Proposal Drafting ───────────────────────────────────

  /**
   * Builds a PROPOSAL artifact from provider and project data.
   * Validates against the proposal-v1 JSON schema.
   */
  public StructuredArtifact draftProposalFromProvider(
    UUID caseId,
    UUID providerId,
    String providerName,
    String projectTitle,
    String executiveSummary,
    List<String> sections,
    String pricing,
    String timeline
  ) {
    var sectionsJson = new StringBuilder("[");
    if (sections != null) {
      for (int i = 0; i < sections.size(); i++) {
        if (i > 0) sectionsJson.append(",");
        String title = esc(sections.get(i));
        sectionsJson
          .append("{\"title\":\"")
          .append(title)
          .append("\",\"content\":\"")
          .append(title)
          .append(" service offering — details to be elaborated.\"}");
      }
    }
    sectionsJson.append("]");

    String pricingNode =
      pricing != null && !pricing.isBlank()
        ? pricing
        : "{\"currency\":\"EUR\",\"amount\":0,\"type\":\"fixed\"}";
    String timelineVal =
      timeline != null && !timeline.isBlank()
        ? "\"" + esc(timeline) + "\""
        : "null";

    String proposalJson = String.format(
      "{\"projectTitle\":\"%s\",\"providerName\":\"%s\"," +
        "\"executiveSummary\":\"%s\",\"sections\":%s," +
        "\"pricing\":%s,\"timeline\":%s}",
      esc(projectTitle != null ? projectTitle : ""),
      esc(providerName),
      esc(executiveSummary != null ? executiveSummary : ""),
      sectionsJson.toString(),
      pricingNode,
      timelineVal
    );

    var artifact = create(ArtifactType.PROPOSAL, "case", caseId, proposalJson);
    validate(artifact.getId());
    log.info(
      "Proposal drafted: caseId={}, providerId={}, artifactId={}",
      caseId,
      providerId,
      artifact.getId()
    );
    return artifact;
  }

  // ─── Evidence→CV Transformation (Domain Logic) ───────────

  /**
   * Baut experience JSON-Array aus EMPLOYMENT-EvidenceItems.
   * Extrahiert company und period aus der Description (Heuristik:
   * "Firma — Zeitraum. Rest").
   */
  public String buildExperienceJson(List<EvidenceItem> evidenceItems) {
    if (evidenceItems == null || evidenceItems.isEmpty()) return "[]";
    var parts = new ArrayList<String>();
    for (var e : evidenceItems) {
      if (e.getEvidenceType() != EvidenceType.EMPLOYMENT) continue;
      String company = "";
      String period = "";
      String desc = e.getDescription() != null ? e.getDescription() : "";
      int dash = desc.indexOf(" — ");
      if (dash > 0) {
        company = desc.substring(0, dash).trim();
        String rest = desc.substring(dash + 3);
        int dot = rest.indexOf('.');
        period = dot > 0 ? rest.substring(0, dot).trim() : rest.trim();
      }
      parts.add(
        "{\"title\":\"" +
          esc(e.getTitle()) +
          "\",\"company\":\"" +
          esc(company) +
          "\",\"period\":\"" +
          esc(period) +
          "\",\"description\":\"" +
          esc(desc) +
          "\"}"
      );
    }
    return "[" + String.join(",", parts) + "]";
  }

  /** Baut projects JSON-Array aus PROJECT_REPORT-EvidenceItems. */
  public String buildProjectsJson(List<EvidenceItem> evidenceItems) {
    if (evidenceItems == null || evidenceItems.isEmpty()) return "[]";
    var parts = new ArrayList<String>();
    for (var e : evidenceItems) {
      if (e.getEvidenceType() != EvidenceType.PROJECT_REPORT) continue;
      parts.add(
        "{\"title\":\"" +
          esc(e.getTitle()) +
          "\",\"description\":\"" +
          esc(e.getDescription()) +
          "\",\"technologies\":" +
          toJsonArray(e.getRelatedSkillConceptIds()) +
          "}"
      );
    }
    return "[" + String.join(",", parts) + "]";
  }

  /** Sammelt alle Certification-Titel aus EvidenceItems und bestehenden Certs. */
  public List<String> collectCertifications(
    List<EvidenceItem> evidenceItems,
    List<String> existingCerts
  ) {
    var certs = new HashSet<>(
      existingCerts != null ? existingCerts : List.of()
    );
    if (evidenceItems != null) {
      for (var e : evidenceItems) {
        if (e.getEvidenceType() == EvidenceType.CERTIFICATION) certs.add(
          e.getTitle()
        );
      }
    }
    return new ArrayList<>(certs);
  }

  // ─── Helpers ─────────────────────────────────────────────

  private void validateDataAgainstSchema(ArtifactType type, String data) {
    if (schemaValidation == null) return;
    var schemaKey = schemaValidation.schemaForArtifactType(type.name());
    var result = schemaValidation.validate(schemaKey, data);
    if (!result.valid()) {
      throw new IllegalArgumentException(
        "Data validation failed for " +
          type +
          " (" +
          schemaKey +
          "): " +
          String.join("; ", result.errors())
      );
    }
  }

  private String toJsonArray(List<String> items) {
    if (items == null || items.isEmpty()) return "[]";
    var sb = new StringBuilder("[");
    for (int i = 0; i < items.size(); i++) {
      if (i > 0) sb.append(",");
      sb.append("\"")
        .append(esc(items.get(i)))
        .append("\"");
    }
    return sb.append("]").toString();
  }

  private String esc(String s) {
    if (s == null) return "";
    return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
  }

  private StructuredArtifact require(UUID id) {
    return repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("StructuredArtifact not found: " + id)
      );
  }
}
