// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.workflow;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.service.ArtifactService;
import bentech.app.applicationops.core.service.CaseService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WorkflowEngineTest {

  @Mock
  CaseService caseService;

  @Mock
  ArtifactService artifactService;

  private WorkflowEngine engine;
  private final UUID caseId = UUID.randomUUID();
  private final UUID providerId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    engine = new WorkflowEngine(caseService, artifactService);
  }

  @Nested
  @DisplayName("Readiness Check")
  class ReadinessCheck {

    @Test
    @DisplayName("Alle Bedingungen erfüllt → ready=true, 100%")
    void allConditionsMet() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.87)
        .setStatus(CaseStatus.APPROVED);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));

      var result = engine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(result.ready()).isTrue();
      assertThat(result.readinessPercent()).isEqualTo(100);
      assertThat(result.outstandingRequirements()).isEmpty();
    }

    @Test
    @DisplayName("Kein Provider → MISSING_PROVIDER")
    void missingProvider() {
      var c = new Case()
        .setId(caseId)
        .setMatchScore(0.9)
        .setStatus(CaseStatus.APPROVED);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      var r = engine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("MISSING_PROVIDER")
      );
    }

    @Test
    @DisplayName("Score zu niedrig → LOW_MATCH_SCORE")
    void lowMatchScore() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.1)
        .setStatus(CaseStatus.APPROVED);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      var r = engine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("LOW_MATCH_SCORE")
      );
    }

    @Test
    @DisplayName("Keine Artifacts → MISSING_ARTIFACTS")
    void missingArtifacts() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.9)
        .setStatus(CaseStatus.APPROVED);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      var r = engine.checkReadiness(caseId, null, null);
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("MISSING_ARTIFACTS")
      );
    }

    @Test
    @DisplayName("Nicht APPROVED → NOT_APPROVED")
    void notApproved() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.9)
        .setStatus(CaseStatus.DOCUMENTING);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      var r = engine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("NOT_APPROVED")
      );
    }

    @Test
    @DisplayName("Mehrere Issues → Readiness < 50%")
    void multipleIssues() {
      var c = new Case()
        .setId(caseId)
        .setMatchScore(0.0)
        .setStatus(CaseStatus.NEW);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      var r = engine.checkReadiness(caseId, null, null);
      assertThat(r.ready()).isFalse();
      assertThat(r.readinessPercent()).isLessThan(50);
      assertThat(r.outstandingRequirements()).hasSizeGreaterThanOrEqualTo(3);
    }
  }

  @Nested
  @DisplayName("Workflow Execution")
  class Execution {

    @Test
    @DisplayName("NEW → startMatching")
    void newToMatching() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.NEW);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      when(caseService.startMatching(caseId)).thenReturn(
        new Case().setId(caseId).setStatus(CaseStatus.MATCHING)
      );

      var result = engine.executeNextStep(caseId, "project_application_v1");
      assertThat(result).hasValue("MATCHING");
      verify(caseService).startMatching(caseId);
    }

    @Test
    @DisplayName("REVIEW → approve")
    void reviewToApproved() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.REVIEW);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      when(caseService.approve(caseId)).thenReturn(
        new Case().setId(caseId).setStatus(CaseStatus.APPROVED)
      );

      var result = engine.executeNextStep(caseId, "project_application_v1");
      assertThat(result).hasValue("APPROVED");
      verify(caseService).approve(caseId);
    }

    @Test
    @DisplayName("APPROVED → submit")
    void approvedToSubmitted() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.APPROVED);
      when(caseService.findById(caseId)).thenReturn(Optional.of(c));
      when(caseService.submit(caseId)).thenReturn(
        new Case().setId(caseId).setStatus(CaseStatus.SUBMITTED)
      );

      var result = engine.executeNextStep(caseId, "project_application_v1");
      assertThat(result).hasValue("SUBMITTED");
      verify(caseService).submit(caseId);
    }

    @Test
    @DisplayName("Unbekannter Workflow → empty")
    void unknownWorkflow() {
      assertThat(engine.executeNextStep(caseId, "nonexistent")).isEmpty();
      verifyNoInteractions(caseService);
    }

    @Test
    @DisplayName("Case nicht gefunden → empty")
    void caseNotFound() {
      when(caseService.findById(any())).thenReturn(Optional.empty());
      assertThat(
        engine.executeNextStep(UUID.randomUUID(), "project_application_v1")
      ).isEmpty();
    }
  }

  @Test
  @DisplayName("Workflow-Definition: 10 Steps + 10 Transitions")
  void workflowDefinition() {
    var def = ProjectApplicationWorkflow.definition();
    assertThat(def.key()).isEqualTo("project_application_v1");
    assertThat(def.steps()).hasSize(10);
    assertThat(def.transitions()).hasSize(10);
  }
}
