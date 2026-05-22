// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.AiClient;
import bentech.app.applicationops.core.domain.EmailDraft;
import bentech.app.applicationops.core.repository.EmailDraftRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verwaltet E-Mail-Entwürfe mit AI-gestütztem Body-Drafting.
 *
 * <p>Der {@link AiClient} generiert den E-Mail-Body basierend auf dem
 * Case-Kontext (Projekt, Provider, Match-Score). Der generierte Entwurf
 * wird als DRAFT gespeichert und erfordert Human Review vor dem Versand.
 *
 */
@Service
@Transactional
public class EmailDraftService {

  private static final Logger log = LoggerFactory.getLogger(
    EmailDraftService.class
  );
  private final EmailDraftRepository repository;
  private final AiClient llmClient;
  private final Clock clock;

  private static final String DRAFT_EMAIL_BODY_PROMPT = """
    Verfasse eine professionelle E-Mail an den Kunden für folgendes Projekt:

    Projekt: %s
    Provider: %s
    Provider-Typ: %s
    Match-Score: %.0f%%
    Skills: %s

    Die E-Mail soll:
    - Den Provider kurz vorstellen (1 Satz)
    - Auf die relevanten Skills und Erfahrung eingehen
    - Den Match-Score erklären ohne zu technisch zu werden
    - Einen klaren Call-to-Action enthalten
    - Professionell aber nicht gestelzt klingen

    Antworte NUR mit dem E-Mail-Text, kein JSON, kein Markdown.
    """;

  public EmailDraftService(
    EmailDraftRepository repository,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) AiClient llmClient,
    Clock clock
  ) {
    this.repository = repository;
    this.llmClient = llmClient;
    this.clock = clock;
  }

  public EmailDraft create(
    UUID caseId,
    String type,
    String subject,
    String body,
    String recipientEmail,
    String recipientName
  ) {
    var draft = new EmailDraft()
      .setCaseId(caseId)
      .setType(type)
      .setSubject(subject)
      .setBody(body)
      .setRecipientEmail(recipientEmail)
      .setRecipientName(recipientName)
      .setStatus("DRAFT");
    log.info("Created email draft: type={}, caseId={}", type, caseId);
    return repository.save(draft);
  }

  /**
   * Erstellt einen E-Mail-Entwurf mit AI-generiertem Body.
   * Der Body wird via LLM aus Projekt-Kontext generiert.
   *
   * @param caseId         the Case UUID
   * @param type           email type (e.g. SUBMISSION, FOLLOWUP)
   * @param subject        email subject line
   * @param recipientEmail recipient address
   * @param recipientName  recipient display name
   * @param projectTitle   the project title for context
   * @param providerName   the matched provider name
   * @param providerType   provider type (FREELANCER, AGENCY, etc.)
   * @param matchScore     match score 0.0-1.0
   * @param skills         comma-separated skill list
   * @return the created EmailDraft with AI-generated body
   */
  public EmailDraft draftWithAi(
    UUID caseId,
    String type,
    String subject,
    String recipientEmail,
    String recipientName,
    String projectTitle,
    String providerName,
    String providerType,
    double matchScore,
    String skills
  ) {
    String body;
    if (llmClient != null) {
      try {
        String prompt = DRAFT_EMAIL_BODY_PROMPT.formatted(
          projectTitle,
          providerName,
          providerType,
          matchScore * 100,
          skills
        );
        body = llmClient.complete("draft_email_body_v1", prompt);
        log.info(
          "AI-drafted email body: caseId={}, type={}, chars={}",
          caseId,
          type,
          body.length()
        );
      } catch (Exception e) {
        log.error(
          "AI email drafting failed, using fallback: caseId={}",
          caseId,
          e
        );
        body = buildFallbackBody(
          projectTitle,
          providerName,
          providerType,
          matchScore,
          skills
        );
      }
    } else {
      log.warn(
        "No AiClient available, using template-based email: caseId={}",
        caseId
      );
      body = buildFallbackBody(
        projectTitle,
        providerName,
        providerType,
        matchScore,
        skills
      );
    }

    return create(caseId, type, subject, body, recipientEmail, recipientName);
  }

  @Transactional(readOnly = true)
  public Optional<EmailDraft> findById(UUID id) {
    return repository.findById(id);
  }

  @Transactional(readOnly = true)
  public List<EmailDraft> findByCase(UUID caseId) {
    return repository.findByCaseId(caseId);
  }

  /** Markiert Entwurf als bereit zum Versand */
  public EmailDraft approve(UUID id) {
    var draft = require(id);
    draft.setStatus("APPROVED");
    log.info("Approved email draft: id={}", id);
    return repository.save(draft);
  }

  /** Markiert Entwurf als gesendet */
  public EmailDraft markSent(UUID id) {
    var draft = require(id);
    draft.setStatus("SENT");
    draft.setSentAt(Instant.now(clock));
    log.info("Marked email as sent: id={}", id);
    return repository.save(draft);
  }

  // ─── Fallback ──────────────────────────────────────────

  private String buildFallbackBody(
    String projectTitle,
    String providerName,
    String providerType,
    double matchScore,
    String skills
  ) {
    return String.format(
      """
      Sehr geehrte Damen und Herren,

      für das Projekt "%s" schlagen wir %s (%s) vor.

      Relevante Skills: %s
      Match-Score: %.0f%%

      Bei Rückfragen stehen wir gerne zur Verfügung.

      Mit freundlichen Grüßen
      """,
      projectTitle,
      providerName,
      providerType,
      skills,
      matchScore * 100
    ).trim();
  }

  private EmailDraft require(UUID id) {
    return repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("EmailDraft not found: " + id)
      );
  }
}
