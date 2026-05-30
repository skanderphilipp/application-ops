// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.StructuredArtifact;
import bentech.app.applicationops.core.domain.enums.ArtifactStatus;
import bentech.app.applicationops.core.domain.enums.ArtifactType;
import bentech.app.applicationops.core.repository.EvidenceItemRepository;
import bentech.app.applicationops.core.repository.StructuredArtifactRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ArtifactServiceTest {

  @Mock
  StructuredArtifactRepository repository;

  @Mock
  EvidenceItemRepository evidenceRepository;

  private ArtifactService service;
  private final UUID artifactId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new ArtifactService(
      repository,
      null,
      evidenceRepository,
      java.time.Clock.systemUTC()
    );
  }

  @Test
  @DisplayName("Artifact erstellen mit Default-Werten")
  void createArtifact() {
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var a = service.create(ArtifactType.CV, "case", UUID.randomUUID(), "{}");
    assertThat(a.getArtifactType()).isEqualTo(ArtifactType.CV);
    assertThat(a.getStatus()).isEqualTo(ArtifactStatus.DRAFT);
    assertThat(a.getVersion()).isEqualTo(1);
    assertThat(a.getSchemaVersion()).isEqualTo("1.0");
  }

  @Test
  @DisplayName("Status-Wechsel: DRAFT → VALIDATED → REVIEW_REQUIRED → APPROVED")
  void statusTransitions() {
    var a = new StructuredArtifact()
      .setId(artifactId)
      .setStatus(ArtifactStatus.DRAFT)
      .setVersion(1);

    when(repository.findById(artifactId)).thenReturn(Optional.of(a));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    a = service.validate(artifactId);
    assertThat(a.getStatus()).isEqualTo(ArtifactStatus.VALIDATED);

    a = service.requestReview(artifactId);
    assertThat(a.getStatus()).isEqualTo(ArtifactStatus.REVIEW_REQUIRED);

    var reviewerId = UUID.randomUUID();
    a = service.approve(artifactId, reviewerId);
    assertThat(a.getStatus()).isEqualTo(ArtifactStatus.APPROVED);
    assertThat(a.getReviewedBy()).isEqualTo(reviewerId);
  }

  @Test
  @DisplayName("createNewVersion: Version inkrementiert, Typ bleibt")
  void newVersionIncrements() {
    var v1 = new StructuredArtifact()
      .setId(artifactId)
      .setArtifactType(ArtifactType.PROPOSAL)
      .setOwnerType("case")
      .setOwnerId(UUID.randomUUID())
      .setStatus(ArtifactStatus.APPROVED)
      .setData("{\"v\":1}")
      .setVersion(3);

    when(repository.findById(artifactId)).thenReturn(Optional.of(v1));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var v2 = service.createNewVersion(artifactId);
    assertThat(v2.getVersion()).isEqualTo(4);
    assertThat(v2.getArtifactType()).isEqualTo(ArtifactType.PROPOSAL);
    assertThat(v2.getStatus()).isEqualTo(ArtifactStatus.DRAFT);
  }

  @Test
  @DisplayName("Archivieren setzt Status auf ARCHIVED")
  void archive() {
    var a = new StructuredArtifact()
      .setId(artifactId)
      .setStatus(ArtifactStatus.APPROVED);
    when(repository.findById(artifactId)).thenReturn(Optional.of(a));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    service.archive(artifactId);
    assertThat(a.getStatus()).isEqualTo(ArtifactStatus.ARCHIVED);
  }

  @Test
  @DisplayName("Nicht-existenter Artifact wirft Exception")
  void nonExistent() {
    when(repository.findById(any())).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.validate(UUID.randomUUID()))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("StructuredArtifact not found");
  }

  @Test
  @DisplayName("Artifact-Daten aktualisieren")
  void updateData() {
    var a = new StructuredArtifact()
      .setId(artifactId)
      .setStatus(ArtifactStatus.DRAFT)
      .setData("{}");
    when(repository.findById(artifactId)).thenReturn(Optional.of(a));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    a = service.update(
      artifactId,
      "{\"headline\":\"Updated\"}",
      ArtifactStatus.VALIDATED
    );
    assertThat(a.getData()).isEqualTo("{\"headline\":\"Updated\"}");
    assertThat(a.getStatus()).isEqualTo(ArtifactStatus.VALIDATED);
  }
}
