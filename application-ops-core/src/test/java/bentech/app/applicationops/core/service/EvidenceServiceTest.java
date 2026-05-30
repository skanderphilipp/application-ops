// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.EvidenceItem;
import bentech.app.applicationops.core.domain.SkillEvidence;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import bentech.app.applicationops.core.domain.enums.SkillRecency;
import bentech.app.applicationops.core.domain.enums.SkillStrength;
import bentech.app.applicationops.core.repository.EvidenceItemRepository;
import bentech.app.applicationops.core.repository.SkillEvidenceRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EvidenceServiceTest {

  @Mock
  private EvidenceItemRepository evidenceRepo;

  @Mock
  private SkillEvidenceRepository skillRepo;

  private EvidenceService service;
  private final UUID providerId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new EvidenceService(evidenceRepo, skillRepo);
  }

  // --- Evidence Items ---

  @Test
  @DisplayName("EvidenceItem anlegen")
  void createEvidence() {
    when(evidenceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

    var evidence = service.createEvidence(
      providerId,
      EvidenceType.CERTIFICATION,
      "Oracle Certified Java Developer",
      "Oracle OCP Java 17 Certification",
      List.of("java", "spring_boot"),
      0.95
    );

    assertThat(evidence.getProviderProfileId()).isEqualTo(providerId);
    assertThat(evidence.getEvidenceType()).isEqualTo(
      EvidenceType.CERTIFICATION
    );
    assertThat(evidence.getTitle()).isEqualTo(
      "Oracle Certified Java Developer"
    );
    assertThat(evidence.getConfidence()).isEqualTo(0.95);
    assertThat(evidence.getRelatedSkillConceptIds()).containsExactly(
      "java",
      "spring_boot"
    );
  }

  @Test
  @DisplayName("EvidenceItem ohne Confidence → defaults to 1.0")
  void createEvidenceDefaultConfidence() {
    when(evidenceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

    var evidence = service.createEvidence(
      providerId,
      EvidenceType.PROJECT_REPORT,
      "E-Commerce Platform",
      "Built a scalable platform",
      List.of("java"),
      null
    );

    assertThat(evidence.getConfidence()).isEqualTo(1.0);
  }

  @Test
  @DisplayName("EvidenceItems nach Provider-ID finden")
  void findByProvider() {
    var item = new EvidenceItem()
      .setProviderProfileId(providerId)
      .setTitle("Certification X");
    when(evidenceRepo.findByProviderProfileId(providerId)).thenReturn(
      List.of(item)
    );

    var results = service.findByProvider(providerId);

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getTitle()).isEqualTo("Certification X");
  }

  // --- Skill Evidence ---

  @Test
  @DisplayName("SkillEvidence neu anlegen (kein existierender Eintrag)")
  void assertSkillNew() {
    when(
      skillRepo.findByProviderProfileIdAndSkillConceptId(providerId, "java")
    ).thenReturn(Optional.empty());
    when(skillRepo.save(any())).thenAnswer(i -> i.getArgument(0));

    var evidence = service.assertSkill(
      providerId,
      "java",
      SkillStrength.STRONG,
      SkillRecency.CURRENT,
      List.of(UUID.randomUUID()),
      0.9
    );

    assertThat(evidence.getProviderProfileId()).isEqualTo(providerId);
    assertThat(evidence.getSkillConceptId()).isEqualTo("java");
    assertThat(evidence.getStrength()).isEqualTo(SkillStrength.STRONG);
    assertThat(evidence.getRecency()).isEqualTo(SkillRecency.CURRENT);
    assertThat(evidence.getConfidence()).isEqualTo(0.9);
  }

  @Test
  @DisplayName("SkillEvidence updaten (existierender Eintrag)")
  void assertSkillUpsert() {
    var existing = new SkillEvidence()
      .setProviderProfileId(providerId)
      .setSkillConceptId("java")
      .setStrength(SkillStrength.WORKING_KNOWLEDGE)
      .setRecency(SkillRecency.HISTORICAL)
      .setConfidence(0.5);

    when(
      skillRepo.findByProviderProfileIdAndSkillConceptId(providerId, "java")
    ).thenReturn(Optional.of(existing));
    when(skillRepo.save(any())).thenAnswer(i -> i.getArgument(0));

    var evidence = service.assertSkill(
      providerId,
      "java",
      SkillStrength.STRONG,
      SkillRecency.CURRENT,
      List.of(),
      0.95
    );

    assertThat(evidence.getStrength()).isEqualTo(SkillStrength.STRONG);
    assertThat(evidence.getRecency()).isEqualTo(SkillRecency.CURRENT);
    assertThat(evidence.getConfidence()).isEqualTo(0.95);
  }

  @Test
  @DisplayName("Skills nach Provider-ID finden")
  void findSkillsByProvider() {
    var se = new SkillEvidence()
      .setProviderProfileId(providerId)
      .setSkillConceptId("java");
    when(skillRepo.findByProviderProfileId(providerId)).thenReturn(List.of(se));

    var results = service.findSkillsByProvider(providerId);

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getSkillConceptId()).isEqualTo("java");
  }

  @Test
  @DisplayName("Einzelnen Skill per Provider + Concept-ID finden — gefunden")
  void findSkillFound() {
    var se = new SkillEvidence()
      .setProviderProfileId(providerId)
      .setSkillConceptId("kubernetes");
    when(
      skillRepo.findByProviderProfileIdAndSkillConceptId(
        providerId,
        "kubernetes"
      )
    ).thenReturn(Optional.of(se));

    var result = service.findSkill(providerId, "kubernetes");

    assertThat(result).isPresent();
    assertThat(result.get().getSkillConceptId()).isEqualTo("kubernetes");
  }

  @Test
  @DisplayName(
    "Einzelnen Skill per Provider + Concept-ID finden — nicht gefunden"
  )
  void findSkillNotFound() {
    when(
      skillRepo.findByProviderProfileIdAndSkillConceptId(providerId, "unknown")
    ).thenReturn(Optional.empty());

    var result = service.findSkill(providerId, "unknown");

    assertThat(result).isEmpty();
  }
}
