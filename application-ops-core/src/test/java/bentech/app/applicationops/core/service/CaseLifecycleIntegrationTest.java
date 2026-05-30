package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class CaseLifecycleIntegrationTest {

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
    "pgvector/pgvector:pg17"
  )
    .withDatabaseName("applicationops")
    .withUsername("appops")
    .withPassword("appops");

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired
  CaseService caseService;

  @Autowired
  ProjectOfferService offerService;

  @Autowired
  ProviderProfileService profileService;

  @Autowired
  MatchingService matchingService;

  @Autowired
  ArtifactService artifactService;

  private UUID offerId;
  private UUID providerId;

  @BeforeEach
  void setUp() {
    var offer = new ProjectOffer()
      .setTitle("Senior AI Architect — FinTech Greenfield")
      .setOrigin(OfferOrigin.INBOUND)
      .setRequirements(
        """
        {"skills":["Java","Spring Boot","AI/LLM","AWS"],"seniority":"SENIOR","industry":"FinTech"}
        """
      );
    offerId = offerService.create(offer).getId();

    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Skander Ben Abdelmalak")
      .setCurrentRole("Senior Software Architect")
      .setSeniority("SENIOR")
      .setSkills(List.of("Java", "Spring Boot", "AWS", "Kubernetes", "AI/LLM"))
      .setYearsOfExperience(12)
      .setSummary("Enterprise Architect mit Fokus auf AI und Cloud.");
    providerId = profileService.create(provider).getId();
  }

  @Nested
  @DisplayName("Case Lifecycle — Happy Path")
  class HappyPath {

    @Test
    @DisplayName(
      "Vollständiger Durchlauf: NEW → MATCHING → POSITIONING → DOCUMENTING → REVIEW → APPROVED → SUBMITTED → WON"
    )
    void fullLifecycle() {
      var c = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.NEW);

      c = caseService.startMatching(c.getId());
      assertThat(c.getStatus()).isEqualTo(CaseStatus.MATCHING);

      var run = matchingService.match(
        c.getId(),
        "AI Architect FinTech",
        List.of("Java", "Spring Boot", "AI/LLM", "AWS"),
        3
      );
      assertThat(run.getReturnedResults()).isGreaterThan(0);

      c = caseService.completeMatching(c.getId(), 0.87, providerId);
      assertThat(c.getStatus()).isEqualTo(CaseStatus.POSITIONING);
      assertThat(c.getMatchScore()).isEqualTo(0.87);

      c = caseService.startDocumentGeneration(c.getId());
      assertThat(c.getStatus()).isEqualTo(CaseStatus.DOCUMENTING);

      c = caseService.submitForReview(c.getId());
      assertThat(c.getStatus()).isEqualTo(CaseStatus.REVIEW);

      c = caseService.requestChanges(c.getId());
      assertThat(c.getStatus()).isEqualTo(CaseStatus.DOCUMENTING);

      c = caseService.submitForReview(c.getId());
      c = caseService.approve(c.getId());
      assertThat(c.getStatus()).isEqualTo(CaseStatus.APPROVED);

      c = caseService.submit(c.getId());
      assertThat(c.getStatus()).isEqualTo(CaseStatus.SUBMITTED);
      assertThat(c.getSubmittedAt()).isNotNull();

      c = caseService.markWon(c.getId());
      assertThat(c.getOutcome()).isEqualTo(CaseOutcome.WON);
      assertThat(c.getClosedAt()).isNotNull();
    }
  }

  @Nested
  @DisplayName("Case — Edge Cases")
  class EdgeCases {

    @Test
    @DisplayName("PROPOSAL-Typ für Consulting Company")
    void proposalCaseForCompany() {
      var company = new ProviderProfile()
        .setType(ProviderType.CONSULTING_COMPANY)
        .setCompanyName("bentech.app")
        .setServiceCategories(List.of("AI Consulting"))
        .setTeamSize(8)
        .setSummary("AI-native Beratung.");
      var companyId = profileService.create(company).getId();

      var c = caseService.createFromOffer(offerId, CaseType.PROPOSAL);
      assertThat(c.getCaseType()).isEqualTo(CaseType.PROPOSAL);
      c = caseService.assignProvider(c.getId(), companyId);
      assertThat(c.getProviderProfileId()).isEqualTo(companyId);
    }

    @Test
    @DisplayName("LOST und WITHDRAWN Outcomes")
    void earlyOutcomes() {
      var c1 = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      c1 = caseService.markLost(c1.getId());
      assertThat(c1.getOutcome()).isEqualTo(CaseOutcome.LOST);

      var c2 = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      c2 = caseService.withdraw(c2.getId());
      assertThat(c2.getOutcome()).isEqualTo(CaseOutcome.WITHDRAWN);
    }

    @Test
    @DisplayName("Nicht-existenter Case wirft Exception")
    void nonExistentCase() {
      assertThatThrownBy(() -> caseService.startMatching(UUID.randomUUID()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Case not found");
    }
  }

  @Nested
  @DisplayName("Matching — Accuracy")
  class MatchingAccuracy {

    @Test
    @DisplayName("Exakter Skill-Match liefert Results")
    void exactSkillMatch() {
      var c = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      var run = matchingService.match(
        c.getId(),
        "test",
        List.of("Java", "Spring Boot"),
        3
      );
      assertThat(run.getReturnedResults()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Kein Skill-Match → keine Results")
    void noSkillMatch() {
      var c = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      var run = matchingService.match(
        c.getId(),
        "test",
        List.of("COBOL", "FORTRAN"),
        3
      );
      assertThat(run.getReturnedResults()).isEqualTo(0);
    }
  }

  @Nested
  @DisplayName("Artifact — Lifecycle")
  class ArtifactLifecycle {

    @Test
    @DisplayName("DRAFT → VALIDATED → REVIEW_REQUIRED → APPROVED")
    void artifactReviewCycle() {
      var c = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      var a = artifactService.create(
        ArtifactType.CV,
        "case",
        c.getId(),
        "{\"headline\":\"Senior AI Architect\"}"
      );
      assertThat(a.getVersion()).isEqualTo(1);
      assertThat(a.getStatus()).isEqualTo(ArtifactStatus.DRAFT);

      a = artifactService.validate(a.getId());
      assertThat(a.getStatus()).isEqualTo(ArtifactStatus.VALIDATED);

      a = artifactService.requestReview(a.getId());
      assertThat(a.getStatus()).isEqualTo(ArtifactStatus.REVIEW_REQUIRED);

      a = artifactService.approve(a.getId(), UUID.randomUUID());
      assertThat(a.getStatus()).isEqualTo(ArtifactStatus.APPROVED);
      assertThat(a.getReviewedBy()).isNotNull();
    }

    @Test
    @DisplayName("createNewVersion inkrementiert")
    void newVersionIncrements() {
      var c = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      var v1 = artifactService.create(
        ArtifactType.CV,
        "case",
        c.getId(),
        "{\"v\":1}"
      );
      var v2 = artifactService.createNewVersion(v1.getId());
      assertThat(v2.getVersion()).isEqualTo(2);
      assertThat(v2.getArtifactType()).isEqualTo(ArtifactType.CV);
    }

    @Test
    @DisplayName("Archivieren")
    void archive() {
      var c = caseService.createFromOffer(offerId, CaseType.APPLICATION);
      var a = artifactService.create(
        ArtifactType.PROPOSAL,
        "case",
        c.getId(),
        "{}"
      );
      artifactService.archive(a.getId());
      assertThat(
        artifactService.findById(a.getId()).orElseThrow().getStatus()
      ).isEqualTo(ArtifactStatus.ARCHIVED);
    }
  }

  @Nested
  @DisplayName("ProviderProfile — CRUD")
  class ProviderCrud {

    @Test
    @DisplayName("CRUD + Deaktivierung")
    void crudFlow() {
      var p = profileService.findById(providerId).orElseThrow();
      assertThat(p.getFullName()).isEqualTo("Skander Ben Abdelmalak");
      assertThat(p.getType()).isEqualTo(ProviderType.INDIVIDUAL_FREELANCER);

      var updated = profileService.update(
        providerId,
        new ProviderProfile().setCurrentRole("Lead AI Architect")
      );
      assertThat(updated.getCurrentRole()).isEqualTo("Lead AI Architect");

      profileService.deactivate(providerId);
      assertThat(
        profileService.findById(providerId).orElseThrow().getStatus()
      ).isEqualTo(ProfileStatus.INACTIVE);
    }

    @Test
    @DisplayName("Nach ProviderType filtern")
    void findByType() {
      profileService.create(
        new ProviderProfile()
          .setType(ProviderType.CONSULTING_COMPANY)
          .setCompanyName("Test GmbH")
          .setSummary("Test")
      );

      assertThat(
        profileService.findByType(ProviderType.INDIVIDUAL_FREELANCER)
      ).isNotEmpty();
      assertThat(
        profileService.findByType(ProviderType.CONSULTING_COMPANY)
      ).isNotEmpty();
    }
  }
}
