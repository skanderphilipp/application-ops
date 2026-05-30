// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseOutcome;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.domain.enums.CaseType;
import bentech.app.applicationops.core.repository.CaseRepository;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CaseServiceTest {

  @Mock
  CaseRepository repository;

  @Mock
  org.springframework.context.ApplicationEventPublisher eventPublisher;

  @Mock
  java.time.Clock clock;

  private CaseService service;
  private final UUID caseId = UUID.randomUUID();
  private final UUID offerId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    lenient().when(clock.instant()).thenReturn(Instant.now());
    lenient().when(clock.getZone()).thenReturn(ZoneId.of("UTC"));
    service = new CaseService(repository, eventPublisher, clock);
  }

  @Test
  @DisplayName("Case erstellen mit APPLICATION-Typ")
  void createFromOffer() {
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    var c = service.createFromOffer(offerId, CaseType.APPLICATION);
    assertThat(c.getProjectOfferId()).isEqualTo(offerId);
    assertThat(c.getCaseType()).isEqualTo(CaseType.APPLICATION);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.NEW);
  }

  @Test
  @DisplayName(
    "State-Transitions: NEW → MATCHING → POSITIONING → DOCUMENTING → REVIEW"
  )
  void stateTransitions() {
    var c = new Case().setId(caseId).setStatus(CaseStatus.NEW);
    when(repository.findById(caseId)).thenReturn(Optional.of(c));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    c = service.startMatching(caseId);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.MATCHING);
    c = service.completeMatching(caseId, 0.87, UUID.randomUUID());
    assertThat(c.getStatus()).isEqualTo(CaseStatus.POSITIONING);
    assertThat(c.getMatchScore()).isEqualTo(0.87);
    c = service.startDocumentGeneration(caseId);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.DOCUMENTING);
    c = service.submitForReview(caseId);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.REVIEW);
    c = service.approve(caseId);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.APPROVED);
  }

  @Test
  @DisplayName("Review → Changes Requested → zurück zu DOCUMENTING")
  void changesRequested() {
    var c = new Case().setId(caseId).setStatus(CaseStatus.REVIEW);
    when(repository.findById(caseId)).thenReturn(Optional.of(c));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    c = service.requestChanges(caseId);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.DOCUMENTING);
  }

  @Test
  @DisplayName("Submission setzt submittedAt")
  void submissionSetsTimestamp() {
    var c = new Case().setId(caseId).setStatus(CaseStatus.APPROVED);
    when(repository.findById(caseId)).thenReturn(Optional.of(c));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    c = service.submit(caseId);
    assertThat(c.getStatus()).isEqualTo(CaseStatus.SUBMITTED);
    assertThat(c.getSubmittedAt()).isNotNull();
  }

  @Test
  @DisplayName("WON setzt Outcome + closedAt")
  void wonSetsOutcome() {
    var c = new Case().setId(caseId).setStatus(CaseStatus.SUBMITTED);
    when(repository.findById(caseId)).thenReturn(Optional.of(c));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    c = service.markWon(caseId);
    assertThat(c.getOutcome()).isEqualTo(CaseOutcome.WON);
    assertThat(c.getClosedAt()).isNotNull();
  }

  @Test
  @DisplayName("LOST setzt Outcome + closedAt")
  void lostSetsOutcome() {
    var c = new Case().setId(caseId).setStatus(CaseStatus.SUBMITTED);
    when(repository.findById(caseId)).thenReturn(Optional.of(c));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    c = service.markLost(caseId);
    assertThat(c.getOutcome()).isEqualTo(CaseOutcome.LOST);
    assertThat(c.getClosedAt()).isNotNull();
  }

  @Test
  @DisplayName("Nicht-existenter Case wirft Exception")
  void nonExistentCase() {
    when(repository.findById(any())).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.startMatching(UUID.randomUUID()))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("Case not found");
  }

  @Test
  @DisplayName("Provider zuweisen")
  void assignProvider() {
    var c = new Case().setId(caseId).setStatus(CaseStatus.NEW);
    var providerId = UUID.randomUUID();
    when(repository.findById(caseId)).thenReturn(Optional.of(c));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    c = service.assignProvider(caseId, providerId);
    assertThat(c.getProviderProfileId()).isEqualTo(providerId);
  }
}
