// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.ai.AiClient;
import bentech.app.applicationops.core.domain.EmailDraft;
import bentech.app.applicationops.core.repository.EmailDraftRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EmailDraftServiceTest {

  @Mock
  private EmailDraftRepository repository;

  @Mock
  private AiClient aiClient;

  @Mock
  private Clock clock;

  private EmailDraftService service;
  private final UUID caseId = UUID.randomUUID();
  private final UUID draftId = UUID.randomUUID();
  private static final Instant FIXED_INSTANT = Instant.parse("2025-06-02T10:00:00Z");

  @BeforeEach
  void setUp() {
    lenient().when(clock.instant()).thenReturn(FIXED_INSTANT);
    lenient().when(clock.getZone()).thenReturn(ZoneId.of("UTC"));
    service = new EmailDraftService(repository, aiClient, clock);
  }

  @Test
  @DisplayName("E-Mail-Entwurf manuell anlegen")
  void createDraft() {
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var draft = service.create(
      caseId,
      "SUBMISSION",
      "Project Proposal",
      "Hello, ...",
      "client@example.com",
      "Client Name"
    );

    assertThat(draft.getCaseId()).isEqualTo(caseId);
    assertThat(draft.getType()).isEqualTo("SUBMISSION");
    assertThat(draft.getSubject()).isEqualTo("Project Proposal");
    assertThat(draft.getBody()).isEqualTo("Hello, ...");
    assertThat(draft.getRecipientEmail()).isEqualTo("client@example.com");
    assertThat(draft.getRecipientName()).isEqualTo("Client Name");
    assertThat(draft.getStatus()).isEqualTo("DRAFT");
  }

  @Test
  @DisplayName("E-Mail-Entwurf mit AI generieren")
  void draftWithAi() {
    var aiGeneratedBody = "Sehr geehrte Damen und Herren, ...";
    when(aiClient.complete(eq("draft_email_body_v1"), anyString()))
      .thenReturn(aiGeneratedBody);
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var draft = service.draftWithAi(
      caseId,
      "SUBMISSION",
      "Subject Line",
      "client@example.com",
      "Client",
      "Backend Project",
      "Jane Doe",
      "INDIVIDUAL_FREELANCER",
      0.85,
      "Java, Spring Boot"
    );

    assertThat(draft.getBody()).isEqualTo(aiGeneratedBody);
    assertThat(draft.getStatus()).isEqualTo("DRAFT");
  }

  @Test
  @DisplayName("E-Mail-Entwurf ohne AI — Fallback-Template")
  void draftWithAiFallback() {
    var nullAiService = new EmailDraftService(repository, null, clock);
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var draft = nullAiService.draftWithAi(
      caseId,
      "SUBMISSION",
      "Subject Line",
      "client@example.com",
      "Client",
      "Backend Project",
      "Jane Doe",
      "INDIVIDUAL_FREELANCER",
      0.85,
      "Java, Spring Boot"
    );

    assertThat(draft.getBody()).contains("Backend Project");
    assertThat(draft.getBody()).contains("Jane Doe");
    assertThat(draft.getBody()).contains("85%");
  }

  @Test
  @DisplayName("AI wirft Exception → Fallback-Template")
  void draftWithAiExceptionFallback() {
    when(aiClient.complete(anyString(), anyString()))
      .thenThrow(new RuntimeException("AI unavailable"));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var draft = service.draftWithAi(
      caseId,
      "SUBMISSION",
      "Subject Line",
      "client@example.com",
      "Client",
      "Backend Project",
      "Jane Doe",
      "INDIVIDUAL_FREELANCER",
      0.85,
      "Java, Spring Boot"
    );

    assertThat(draft.getBody()).contains("Backend Project");
    assertThat(draft.getBody()).contains("Jane Doe");
  }

  @Test
  @DisplayName("E-Mail-Entwurf per ID finden — gefunden")
  void findByIdFound() {
    var draft = new EmailDraft().setId(draftId).setSubject("Hello");
    when(repository.findById(draftId)).thenReturn(Optional.of(draft));

    var result = service.findById(draftId);

    assertThat(result).isPresent();
    assertThat(result.get().getSubject()).isEqualTo("Hello");
  }

  @Test
  @DisplayName("E-Mail-Entwurf per ID finden — nicht gefunden")
  void findByIdNotFound() {
    when(repository.findById(draftId)).thenReturn(Optional.empty());

    var result = service.findById(draftId);

    assertThat(result).isEmpty();
  }

  @Test
  @DisplayName("E-Mail-Entwürfe nach Case-ID finden")
  void findByCase() {
    var draft = new EmailDraft().setCaseId(caseId).setSubject("Project A");
    when(repository.findByCaseId(caseId)).thenReturn(List.of(draft));

    var results = service.findByCase(caseId);

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getCaseId()).isEqualTo(caseId);
  }

  @Test
  @DisplayName("Entwurf approven → Status APPROVED")
  void approveDraft() {
    var draft = new EmailDraft().setId(draftId).setStatus("DRAFT");
    when(repository.findById(draftId)).thenReturn(Optional.of(draft));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var approved = service.approve(draftId);

    assertThat(approved.getStatus()).isEqualTo("APPROVED");
  }

  @Test
  @DisplayName("Als gesendet markieren → Status SENT + sentAt gesetzt")
  void markSent() {
    var draft = new EmailDraft().setId(draftId).setStatus("APPROVED");
    when(repository.findById(draftId)).thenReturn(Optional.of(draft));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var sent = service.markSent(draftId);

    assertThat(sent.getStatus()).isEqualTo("SENT");
    assertThat(sent.getSentAt()).isEqualTo(FIXED_INSTANT);
  }
}
