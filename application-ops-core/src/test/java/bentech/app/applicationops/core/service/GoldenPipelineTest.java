// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.ai.SchemaValidationService;
import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.StructuredArtifact;
import bentech.app.applicationops.core.domain.enums.*;
import bentech.app.applicationops.core.repository.*;
import bentech.app.applicationops.core.workflow.WorkflowEngine;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Golden Pipeline Test — End-to-End Test der gesamten Engine.
 *
 * Testet den vollständigen Happy-Path von Offer → Case → Match → Artifact → Submit
 * sowie Edge Cases: unmatching skills, invalid transitions, schema violations.
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Golden Pipeline — End-to-End Engine Test")
class GoldenPipelineTest {

  @Mock
  CaseRepository caseRepo;

  @Mock
  org.springframework.context.ApplicationEventPublisher eventPublisher;

  @Mock
  StructuredArtifactRepository artifactRepo;

  @Mock
  ProviderProfileRepository profileRepo;

  @Mock
  MatchRunRepository matchRunRepo;

  @Mock
  MatchResultRepository matchResultRepo;

  @Mock
  java.time.Clock clock;

  private CaseService caseService;
  private ArtifactService artifactService;
  private SchemaValidationService schemaValidation;
  private WorkflowEngine workflowEngine;

  private final UUID caseId = UUID.randomUUID();
  private final UUID offerId = UUID.randomUUID();
  private final UUID providerId = UUID.randomUUID();
  private final UUID artifactId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    lenient().when(clock.instant()).thenReturn(java.time.Instant.now());
    lenient().when(clock.getZone()).thenReturn(java.time.ZoneId.of("UTC"));
    caseService = new CaseService(caseRepo, eventPublisher, clock);
    schemaValidation = new SchemaValidationService();
    artifactService = new ArtifactService(
      artifactRepo,
      schemaValidation,
      null,
      clock
    );
    workflowEngine = new WorkflowEngine(caseService, artifactService);
  }

  // ═══════════════════════════════════════════════════════════
  // Pipeline: Full Happy-Path
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("Full Pipeline: Offer → WON")
  class FullPipeline {

    @Test
    @DisplayName(
      "End-to-End: NEW → MATCHING → POSITIONING → DOCUMENTING → REVIEW → APPROVED → SUBMITTED → WON"
    )
    void fullHappyPath() {
      // 1. Create Case
      var c = new Case()
        .setId(caseId)
        .setProjectOfferId(offerId)
        .setCaseType(CaseType.APPLICATION)
        .setStatus(CaseStatus.NEW);
      when(caseRepo.save(any())).thenAnswer(i -> i.getArgument(0));
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      c = caseService.startMatching(caseId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.MATCHING);

      // 2. Complete Matching (MATCHING → POSITIONING)
      c.setStatus(CaseStatus.MATCHING); // Mock state from DB
      var providerId = UUID.randomUUID();
      c = caseService.completeMatching(caseId, 0.92, providerId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.POSITIONING);
      assertThat(c.getMatchScore()).isEqualTo(0.92);
      assertThat(c.getProviderProfileId()).isEqualTo(providerId);

      // 3. Start Document Generation
      c.setStatus(CaseStatus.POSITIONING);
      c = caseService.startDocumentGeneration(caseId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.DOCUMENTING);

      // 4. Submit for Review
      c.setStatus(CaseStatus.DOCUMENTING);
      c = caseService.submitForReview(caseId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.REVIEW);

      // 5. Approve
      c.setStatus(CaseStatus.REVIEW);
      c = caseService.approve(caseId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.APPROVED);

      // 6. Submit
      c.setStatus(CaseStatus.APPROVED);
      c = caseService.submit(caseId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.SUBMITTED);
      assertThat(c.getSubmittedAt()).isNotNull();

      // 7. Win
      c.setStatus(CaseStatus.SUBMITTED);
      c = caseService.markWon(caseId);
      assertThat(c.getOutcome()).isEqualTo(CaseOutcome.WON);
      assertThat(c.getClosedAt()).isNotNull();
      assertThat(c.getStatus()).isEqualTo(CaseStatus.WON);
    }
  }

  // ═══════════════════════════════════════════════════════════
  // State Machine: Invalid Transitions
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("State Machine: Invalid Transitions")
  class InvalidTransitions {

    @Test
    @DisplayName("WON → MATCHING ist illegal")
    void wonCannotGoToMatching() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.WON);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      assertThatThrownBy(() -> caseService.startMatching(caseId))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Invalid transition")
        .hasMessageContaining("WON → MATCHING");
    }

    @Test
    @DisplayName("SUBMITTED → startMatching ist illegal (direkter Sprung)")
    void submittedCannotStartMatching() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.SUBMITTED);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      assertThatThrownBy(() -> caseService.startMatching(caseId))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Invalid transition");
    }

    @Test
    @DisplayName("LOST → WON ist illegal")
    void lostCannotWinAgain() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.LOST);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      assertThatThrownBy(() -> caseService.markWon(caseId))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("LOST → WON");
    }

    @Test
    @DisplayName("Terminaler Status kann nicht withdrawn werden")
    void terminalCannotWithdraw() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.WON);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      assertThatThrownBy(() -> caseService.withdraw(caseId))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Cannot withdraw from terminal state");
    }

    @Test
    @DisplayName("NEW → DOCUMENTING ist illegal (überspringt Schritte)")
    void newCannotJumpToDocumenting() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.NEW);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      assertThatThrownBy(() -> caseService.startDocumentGeneration(caseId))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("NEW → DOCUMENTING");
    }
  }

  // ═══════════════════════════════════════════════════════════
  // State Machine: Valid Transitions
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("State Machine: Valid Transitions")
  class ValidTransitions {

    @Test
    @DisplayName("REVIEW → DOCUMENTING (Changes Requested) ist erlaubt")
    void reviewBackToDocumentingIsAllowed() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.REVIEW);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));
      when(caseRepo.save(any())).thenAnswer(i -> i.getArgument(0));

      c = caseService.requestChanges(caseId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.DOCUMENTING);
    }

    @Test
    @DisplayName("Withdraw aus NEW ist erlaubt")
    void withdrawFromNewIsAllowed() {
      var c = new Case().setId(caseId).setStatus(CaseStatus.NEW);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));
      when(caseRepo.save(any())).thenAnswer(i -> i.getArgument(0));

      c = caseService.withdraw(caseId);
      assertThat(c.getOutcome()).isEqualTo(CaseOutcome.WITHDRAWN);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.WITHDRAWN);
    }

    @Test
    @DisplayName("Withdraw aus allen nicht-terminalen States")
    void withdrawFromAnyNonTerminal() {
      for (var state : List.of(
        CaseStatus.NEW,
        CaseStatus.MATCHING,
        CaseStatus.POSITIONING,
        CaseStatus.DOCUMENTING,
        CaseStatus.REVIEW,
        CaseStatus.APPROVED,
        CaseStatus.SUBMITTED
      )) {
        var c = new Case().setId(UUID.randomUUID()).setStatus(state);
        when(caseRepo.findById(c.getId())).thenReturn(Optional.of(c));
        when(caseRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        c = caseService.withdraw(c.getId());
        assertThat(c.getStatus())
          .isEqualTo(CaseStatus.WITHDRAWN)
          .as("Should be able to withdraw from " + state);
      }
    }
  }

  // ═══════════════════════════════════════════════════════════
  // Schema Validation: CV
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("Schema Validation: CV v1")
  class CvV1Validation {

    @Test
    @DisplayName("Valides CV v1 passiert")
    void validCvV1Passes() {
      String data = """
        {"headline":"Senior Architect","summary":"Experienced","skills":["java","spring"]}
        """;
      var result = schemaValidation.validate("cv-v1", data);
      assertThat(result.valid()).isTrue();
    }

    @Test
    @DisplayName("CV ohne headline failt")
    void missingHeadlineFails() {
      String data = """
        {"summary":"Experienced","skills":["java"]}
        """;
      var result = schemaValidation.validate("cv-v1", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e ->
        e.contains("MISSING_REQUIRED: headline")
      );
    }

    @Test
    @DisplayName("CV mit leerem skills-Array failt")
    void emptySkillsFails() {
      String data = """
        {"headline":"Dev","summary":"E","skills":[]}
        """;
      var result = schemaValidation.validate("cv-v1", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e -> e.contains("MIN_ITEMS"));
    }

    @Test
    @DisplayName("Golden CV v2 valide")
    void goldenCvV2Valid() {
      String data = GoldenFixtures.validCvV2(UUID.randomUUID());
      var result = schemaValidation.validate("cv-v2", data);
      assertThat(result.valid())
        .withFailMessage(() -> "Validation errors: " + result.errors())
        .isTrue();
    }

    @Test
    @DisplayName("Ungültiges CV — fehlende experience in v2")
    void missingExperienceInV2() {
      String data = GoldenFixtures.invalidCvV2_MissingExperience();
      var result = schemaValidation.validate("cv-v2", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e ->
        e.contains("MISSING_REQUIRED: experience")
      );
    }

    @Test
    @DisplayName("Ungültiges CV — leere headline")
    void emptyHeadlineFailsV2() {
      String data = GoldenFixtures.invalidCvV2_EmptyHeadline();
      var result = schemaValidation.validate("cv-v2", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e -> e.contains("MIN_LENGTH"));
    }
  }

  // ═══════════════════════════════════════════════════════════
  // Schema Validation: Company Profile & Proposal
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("Schema Validation: Company Profile")
  class CompanyProfileValidation {

    @Test
    @DisplayName("Golden Company Profile valide")
    void validCompanyProfile() {
      var result = schemaValidation.validate(
        "company-profile-v1",
        GoldenFixtures.validCompanyProfile()
      );
      assertThat(result.valid()).isTrue();
    }

    @Test
    @DisplayName("Fehlendes companyName failt")
    void missingCompanyName() {
      String data = """
        {"description":"Some description that is long enough for 20 chars."}
        """;
      var result = schemaValidation.validate("company-profile-v1", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e ->
        e.contains("MISSING_REQUIRED: companyName")
      );
    }

    @Test
    @DisplayName("Zu kurze description failt")
    void descriptionTooShort() {
      String data = """
        {"companyName":"ACME","description":"short"}
        """;
      var result = schemaValidation.validate("company-profile-v1", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e -> e.contains("MIN_LENGTH"));
    }
  }

  @Nested
  @DisplayName("Schema Validation: Proposal")
  class ProposalValidation {

    @Test
    @DisplayName("Golden Proposal valide")
    void validProposal() {
      var result = schemaValidation.validate(
        "proposal-v1",
        GoldenFixtures.validProposal()
      );
      assertThat(result.valid()).isTrue();
    }

    @Test
    @DisplayName("Falscher Pricing-Typ failt (enum)")
    void invalidPricingType() {
      String data = """
        {"projectTitle":"P","providerName":"B","sections":[{"title":"S","content":"Content here long enough plus more"}],
         "pricing":{"currency":"EUR","amount":100,"type":"subscription"}}
        """;
      var result = schemaValidation.validate("proposal-v1", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e -> e.contains("ENUM_MISMATCH"));
    }

    @Test
    @DisplayName("Falsche Currency (regex failt)")
    void invalidCurrencyPattern() {
      String data = """
        {"projectTitle":"P","providerName":"B","sections":[{"title":"S","content":"Content here long enough"}],
         "pricing":{"currency":"euro","amount":100,"type":"fixed"}}
        """;
      var result = schemaValidation.validate("proposal-v1", data);
      assertThat(result.valid()).isFalse();
      assertThat(result.errors()).anyMatch(e -> e.contains("PATTERN_MISMATCH"));
    }
  }

  // ═══════════════════════════════════════════════════════════
  // Schema Registry: ArtifactType → SchemaKey Mapping
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("Schema Registry: ArtifactType → SchemaKey")
  class SchemaRegistry {

    @Test
    @DisplayName("CV → cv-v2")
    void cvMapsToCvV2() {
      assertThat(schemaValidation.schemaForArtifactType("CV")).isEqualTo(
        "cv-v2"
      );
    }

    @Test
    @DisplayName("COMPANY_PROFILE → company-profile-v1")
    void companyProfileMapsCorrectly() {
      assertThat(
        schemaValidation.schemaForArtifactType("COMPANY_PROFILE")
      ).isEqualTo("company-profile-v1");
    }

    @Test
    @DisplayName("PROPOSAL → proposal-v1")
    void proposalMapsCorrectly() {
      assertThat(schemaValidation.schemaForArtifactType("PROPOSAL")).isEqualTo(
        "proposal-v1"
      );
    }

    @Test
    @DisplayName("Alle registrierten Schemas erreichbar")
    void allSchemasAccessible() {
      assertThat(schemaValidation.availableSchemas()).contains(
        "cv-v1",
        "cv-v2",
        "company-profile-v1",
        "proposal-v1",
        "capability-statement-v1"
      );
    }
  }

  // ═══════════════════════════════════════════════════════════
  // ArtifactService: Schema Validation Integration
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("ArtifactService: Validate() enforces schema")
  class ArtifactValidateEnforcesSchema {

    @Test
    @DisplayName("validate() mit gültigen CV-Daten passiert")
    void validateWithValidCv() {
      String validData = GoldenFixtures.validCvV2(UUID.randomUUID());
      var a = new StructuredArtifact()
        .setId(artifactId)
        .setArtifactType(ArtifactType.CV)
        .setStatus(ArtifactStatus.DRAFT)
        .setData(validData)
        .setVersion(1);

      when(artifactRepo.findById(artifactId)).thenReturn(Optional.of(a));
      when(artifactRepo.save(any())).thenAnswer(i -> i.getArgument(0));

      var result = artifactService.validate(artifactId);
      assertThat(result.getStatus()).isEqualTo(ArtifactStatus.VALIDATED);
    }

    @Test
    @DisplayName("validate() mit ungültigen Daten wirft Exception")
    void validateWithInvalidDataThrows() {
      var a = new StructuredArtifact()
        .setId(artifactId)
        .setArtifactType(ArtifactType.CV)
        .setStatus(ArtifactStatus.DRAFT)
        .setData("{\"invalid\": true}")
        .setVersion(1);

      when(artifactRepo.findById(artifactId)).thenReturn(Optional.of(a));

      assertThatThrownBy(() -> artifactService.validate(artifactId))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Schema validation failed");
    }

    @Test
    @DisplayName("update() mit gültigen Daten passiert")
    void updateWithValidData() {
      var a = new StructuredArtifact()
        .setId(artifactId)
        .setArtifactType(ArtifactType.CV)
        .setStatus(ArtifactStatus.DRAFT)
        .setData("{}")
        .setVersion(1);
      String newData = GoldenFixtures.validCvV2(UUID.randomUUID());

      when(artifactRepo.findById(artifactId)).thenReturn(Optional.of(a));
      when(artifactRepo.save(any())).thenAnswer(i -> i.getArgument(0));

      var result = artifactService.update(artifactId, newData, null);
      assertThat(result.getData()).isEqualTo(newData);
    }

    @Test
    @DisplayName("update() mit ungültigen Daten wirft Exception")
    void updateWithInvalidDataThrows() {
      var a = new StructuredArtifact()
        .setId(artifactId)
        .setArtifactType(ArtifactType.CV)
        .setStatus(ArtifactStatus.DRAFT)
        .setData("{}")
        .setVersion(1);

      when(artifactRepo.findById(artifactId)).thenReturn(Optional.of(a));

      assertThatThrownBy(() ->
        artifactService.update(artifactId, "{\"headline\":\"\"}", null)
      )
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Data validation failed");
    }
  }

  // ═══════════════════════════════════════════════════════════
  // Workflow Engine: Readiness Checks
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("Workflow Engine: Readiness")
  class WorkflowReadiness {

    @Test
    @DisplayName("Ready: Provider + Score + Artifacts + APPROVED")
    void fullyReady() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.85)
        .setStatus(CaseStatus.APPROVED);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      var r = workflowEngine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isTrue();
      assertThat(r.readinessPercent()).isEqualTo(100);
    }

    @Test
    @DisplayName("Not ready: MISSING_PROVIDER")
    void missingProvider() {
      var c = new Case()
        .setId(caseId)
        .setMatchScore(0.9)
        .setStatus(CaseStatus.APPROVED);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      var r = workflowEngine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("MISSING_PROVIDER")
      );
    }

    @Test
    @DisplayName("Not ready: LOW_MATCH_SCORE")
    void lowMatchScore() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.1)
        .setStatus(CaseStatus.APPROVED);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      var r = workflowEngine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("LOW_MATCH_SCORE")
      );
    }

    @Test
    @DisplayName("Not ready: Status nicht APPROVED")
    void notApproved() {
      var c = new Case()
        .setId(caseId)
        .setProviderProfileId(providerId)
        .setMatchScore(0.9)
        .setStatus(CaseStatus.DOCUMENTING);
      when(caseRepo.findById(caseId)).thenReturn(Optional.of(c));

      var r = workflowEngine.checkReadiness(caseId, null, List.of("a1"));
      assertThat(r.ready()).isFalse();
      assertThat(r.outstandingRequirements()).anyMatch(s ->
        s.contains("NOT_APPROVED")
      );
    }
  }

  // ═══════════════════════════════════════════════════════════
  // Golden Dataset: Data Integrity
  // ═══════════════════════════════════════════════════════════

  @Nested
  @DisplayName("Golden Dataset: Data Integrity")
  class GoldenDataIntegrity {

    @Test
    @DisplayName("Alle Provider-Typen haben gültige Felder")
    void allProviderTypesValid() {
      var providers = List.of(
        GoldenFixtures.skanderFreelancer(),
        GoldenFixtures.mariaFrontend(),
        GoldenFixtures.bentechConsulting(),
        GoldenFixtures.digitalAgency(),
        GoldenFixtures.reaktlySolution(),
        GoldenFixtures.deliveryTeam()
      );

      for (var p : providers) {
        assertThat(p.getType()).isNotNull();
        assertThat(p.getSummary()).isNotBlank();
        // Person oder Company hat Namen
        assertThat(p.getFullName() != null || p.getCompanyName() != null)
          .isTrue()
          .as("Provider of type " + p.getType() + " must have a name");
        assertThat(p.getStatus()).isNull(); // wird von DB gesetzt
      }
    }

    @Test
    @DisplayName("Alle Offers haben Titel + Description")
    void allOffersValid() {
      var offers = List.of(
        GoldenFixtures.seniorApiArchitectOffer(),
        GoldenFixtures.frontendDeveloperOffer(),
        GoldenFixtures.nicheDataScienceOffer(),
        GoldenFixtures.digitalTransformationOffer()
      );

      for (var o : offers) {
        assertThat(o.getTitle()).isNotBlank();
        assertThat(o.getDescription()).isNotBlank();
        assertThat(o.getOrigin()).isEqualTo(OfferOrigin.INBOUND);
        assertThat(o.getStatus()).isEqualTo(OfferStatus.NEW);
      }
    }

    @Test
    @DisplayName("Skander hat 20 Skills + 3 Certifications")
    void skanderDataComplete() {
      var p = GoldenFixtures.skanderFreelancer();
      assertThat(p.getSkills()).hasSizeGreaterThanOrEqualTo(20);
      assertThat(p.getCertifications()).hasSize(3);
      assertThat(p.getYearsOfExperience()).isEqualTo(12);
      assertThat(p.getSeniority()).isEqualTo("SENIOR");
    }

    @Test
    @DisplayName("Digital Agency hat 80 Team Size")
    void agencyTeamSize() {
      var p = GoldenFixtures.digitalAgency();
      assertThat(p.getTeamSize()).isEqualTo(80);
      assertThat(p.getType()).isEqualTo(ProviderType.AGENCY);
    }
  }
}
