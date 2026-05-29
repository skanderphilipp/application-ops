// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.workflow;

import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.service.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Führt Workflow-Steps aus — AI_TASK, TOOL_CALL, CONDITION, APPROVAL.
 * Spring AI Process Guard: AI suggests, deterministic gates decide.
 *
 */
@Component
public class WorkflowEngine {

  private static final Logger log = LoggerFactory.getLogger(
    WorkflowEngine.class
  );
  private final CaseService caseService;
  private final ArtifactService artifactService;
  private final Map<String, WorkflowDefinition> definitions = new HashMap<>();

  public WorkflowEngine(
    CaseService caseService,
    ArtifactService artifactService
  ) {
    this.caseService = caseService;
    this.artifactService = artifactService;
    register(ProjectApplicationWorkflow.definition());
  }

  public void register(WorkflowDefinition def) {
    definitions.put(def.key(), def);
    log.info("Registered workflow: {}", def.key());
  }

  public Optional<String> executeNextStep(UUID caseId, String workflowKey) {
    var def = definitions.get(workflowKey);
    if (def == null) return Optional.empty();
    var c = caseService.findById(caseId).orElse(null);
    if (c == null) return Optional.empty();

    // Legacy fallback: status-based transitions (works without LLM)
    return switch (c.getStatus()) {
      case NEW -> {
        caseService.startMatching(caseId);
        yield Optional.of("MATCHING");
      }
      case REVIEW -> {
        caseService.approve(caseId);
        yield Optional.of("APPROVED");
      }
      case APPROVED -> {
        caseService.submit(caseId);
        yield Optional.of("SUBMITTED");
      }
      default -> Optional.empty();
    };
  }

  public ReadinessResult checkReadiness(
    UUID caseId,
    UUID providerId,
    List<String> artifactIds
  ) {
    var issues = new ArrayList<String>();
    var c = caseService.findById(caseId).orElse(null);
    if (c == null) return new ReadinessResult(
      false,
      List.of("Case not found"),
      0
    );
    if (c.getProviderProfileId() == null && providerId == null) issues.add(
      "MISSING_PROVIDER: Kein ProviderProfile zugewiesen"
    );
    if (c.getMatchScore() == null || c.getMatchScore() < 0.3) issues.add(
      "LOW_MATCH_SCORE: Matching nicht abgeschlossen oder Score zu niedrig"
    );
    if (artifactIds == null || artifactIds.isEmpty()) issues.add(
      "MISSING_ARTIFACTS: Keine StructuredArtifacts erstellt"
    );
    if (c.getStatus() != CaseStatus.APPROVED) issues.add(
      "NOT_APPROVED: Case Status ist " + c.getStatus() + ", benötigt APPROVED"
    );
    boolean ready = issues.isEmpty();
    return new ReadinessResult(
      ready,
      issues,
      ready ? 100 : Math.max(0, 100 - issues.size() * 25)
    );
  }

  public record ReadinessResult(
    boolean ready,
    List<String> outstandingRequirements,
    int readinessPercent
  ) {}
}
