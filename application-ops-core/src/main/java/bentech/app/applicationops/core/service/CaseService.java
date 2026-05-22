// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseOutcome;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.domain.enums.CaseType;
import bentech.app.applicationops.core.event.CaseCompletedEvent;
import bentech.app.applicationops.core.repository.CaseRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestriert den gesamten Case-Lifecycle.
 *
 * State-Machine mit validierten Transitions.
 * Jede Statusänderung prüft gegen erlaubte Übergänge.
 *
 * NEW → MATCHING → POSITIONING → DOCUMENTING → REVIEW → APPROVED → SUBMITTED → WON/LOST
 *
 */
@Service
@Transactional
public class CaseService {

  private static final Logger log = LoggerFactory.getLogger(CaseService.class);
  private final CaseRepository repository;
  private final ApplicationEventPublisher eventPublisher;
  private final Clock clock;

  public CaseService(
    CaseRepository repository,
    ApplicationEventPublisher eventPublisher,
    Clock clock
  ) {
    this.repository = repository;
    this.eventPublisher = eventPublisher;
    this.clock = clock;
  }

  /** Erstellt einen neuen Case aus einem ProjectOffer */
  public Case createFromOffer(UUID projectOfferId, CaseType caseType) {
    var c = new Case()
      .setProjectOfferId(projectOfferId)
      .setCaseType(caseType)
      .setStatus(CaseStatus.NEW);
    log.info("Creating Case: offerId={}, type={}", projectOfferId, caseType);
    return repository.save(c);
  }

  @Transactional(readOnly = true)
  public Optional<Case> findById(UUID id) {
    return repository.findById(id);
  }

  @Transactional(readOnly = true)
  public List<Case> findAll() {
    return repository.findAll();
  }

  @Transactional(readOnly = true)
  public Page<Case> findAll(Pageable pageable) {
    return repository.findAllBy(pageable);
  }

  @Transactional(readOnly = true)
  public List<Case> findByTypeAndStatus(CaseType type, CaseStatus status) {
    return repository.findByCaseTypeAndStatus(type, status);
  }

  @Transactional(readOnly = true)
  public List<Case> findByOffer(UUID projectOfferId) {
    return repository.findByProjectOfferId(projectOfferId);
  }

  @Transactional(readOnly = true)
  public Page<Case> findByOffer(UUID projectOfferId, Pageable pageable) {
    return repository.findByProjectOfferId(projectOfferId, pageable);
  }

  // --- Allowed State Transitions ---
  private static final Map<CaseStatus, Set<CaseStatus>> ALLOWED = Map.ofEntries(
    Map.entry(
      CaseStatus.NEW,
      Set.of(CaseStatus.MATCHING, CaseStatus.WITHDRAWN)
    ),
    Map.entry(
      CaseStatus.MATCHING,
      Set.of(CaseStatus.POSITIONING, CaseStatus.WITHDRAWN)
    ),
    Map.entry(
      CaseStatus.POSITIONING,
      Set.of(CaseStatus.DOCUMENTING, CaseStatus.WITHDRAWN)
    ),
    Map.entry(
      CaseStatus.DOCUMENTING,
      Set.of(CaseStatus.REVIEW, CaseStatus.WITHDRAWN)
    ),
    Map.entry(
      CaseStatus.REVIEW,
      Set.of(CaseStatus.APPROVED, CaseStatus.DOCUMENTING, CaseStatus.WITHDRAWN)
    ),
    Map.entry(
      CaseStatus.APPROVED,
      Set.of(CaseStatus.SUBMITTED, CaseStatus.WITHDRAWN)
    ),
    Map.entry(
      CaseStatus.SUBMITTED,
      Set.of(CaseStatus.WON, CaseStatus.LOST, CaseStatus.WITHDRAWN)
    ),
    Map.entry(CaseStatus.WON, Set.of()),
    Map.entry(CaseStatus.LOST, Set.of()),
    Map.entry(CaseStatus.WITHDRAWN, Set.of())
  );

  // --- State Transitions ---

  public Case assignProvider(UUID caseId, UUID providerProfileId) {
    var c = require(caseId);
    c.setProviderProfileId(providerProfileId);
    log.info(
      "Assigned provider to Case: caseId={}, providerId={}",
      caseId,
      providerProfileId
    );
    return repository.save(c);
  }

  public Case startMatching(UUID caseId) {
    return transition(caseId, CaseStatus.MATCHING);
  }

  /**
   * Matching abschließen und Provider auswählen.
   *
   */
  public Case completeMatching(
    UUID caseId,
    Double matchScore,
    UUID selectedProviderId
  ) {
    var c = require(caseId);
    assertTransition(c.getStatus(), CaseStatus.POSITIONING, "completeMatching");
    c.setMatchScore(matchScore);
    c.setProviderProfileId(selectedProviderId);
    c.setStatus(CaseStatus.POSITIONING);
    log.info(
      "Matching complete: caseId={}, score={}, providerId={}",
      caseId,
      matchScore,
      selectedProviderId
    );
    return repository.save(c);
  }

  public Case startDocumentGeneration(UUID caseId) {
    return transition(caseId, CaseStatus.DOCUMENTING);
  }

  public Case submitForReview(UUID caseId) {
    return transition(caseId, CaseStatus.REVIEW);
  }

  public Case approve(UUID caseId) {
    return transition(caseId, CaseStatus.APPROVED);
  }

  public Case requestChanges(UUID caseId) {
    return transition(caseId, CaseStatus.DOCUMENTING);
  }

  public Case submit(UUID caseId) {
    var c = require(caseId);
    assertTransition(c.getStatus(), CaseStatus.SUBMITTED, "submit");
    c.setStatus(CaseStatus.SUBMITTED);
    c.setSubmittedAt(Instant.now(clock));
    log.info("Case submitted: caseId={}", caseId);
    return repository.save(c);
  }

  public Case markWon(UUID caseId) {
    return close(caseId, CaseOutcome.WON);
  }

  public Case markLost(UUID caseId) {
    return close(caseId, CaseOutcome.LOST);
  }

  public Case withdraw(UUID caseId) {
    return close(caseId, CaseOutcome.WITHDRAWN);
  }

  // --- Helpers ---

  private Case require(UUID id) {
    return repository
      .findById(id)
      .orElseThrow(() -> new IllegalArgumentException("Case not found: " + id));
  }

  private Case transition(UUID caseId, CaseStatus target) {
    var c = require(caseId);
    assertTransition(c.getStatus(), target, "transition");
    log.info(
      "Case transition: caseId={}, {}→{}",
      caseId,
      c.getStatus(),
      target
    );
    c.setStatus(target);
    return repository.save(c);
  }

  /** Prüft ob eine Transition erlaubt ist. */
  private void assertTransition(CaseStatus from, CaseStatus to, String action) {
    Set<CaseStatus> allowed = ALLOWED.getOrDefault(from, Set.of());
    if (!allowed.contains(to)) {
      throw new IllegalStateException(
        "Invalid transition for %s: %s → %s (allowed: %s)".formatted(
          action,
          from,
          to,
          allowed
        )
      );
    }
  }

  private Case close(UUID caseId, CaseOutcome outcome) {
    var c = require(caseId);
    CaseStatus target = switch (outcome) {
      case WON -> CaseStatus.WON;
      case LOST -> CaseStatus.LOST;
      case WITHDRAWN -> CaseStatus.WITHDRAWN;
      case EXPIRED -> CaseStatus.LOST;
    };
    // WITHDRAWN ist von jedem nicht-terminalen Status erlaubt
    if (outcome != CaseOutcome.WITHDRAWN) {
      assertTransition(c.getStatus(), target, "close");
    } else if (
      ALLOWED.getOrDefault(c.getStatus(), Set.of()).isEmpty() &&
      c.getStatus() != CaseStatus.WITHDRAWN
    ) {
      throw new IllegalStateException(
        "Cannot withdraw from terminal state: " + c.getStatus()
      );
    }
    c.setOutcome(outcome);
    c.setClosedAt(Instant.now(clock));
    c.setStatus(target);
    var saved = repository.save(c);
    log.info("Case closed: caseId={}, outcome={}", caseId, outcome);

    // Fire event for integration layer (NATS, CRM sync, analytics)
    eventPublisher.publishEvent(
      new CaseCompletedEvent(
        saved.getId(),
        saved.getProjectOfferId(),
        saved.getProviderProfileId(),
        outcome,
        saved.getMatchScore() != null ? saved.getMatchScore() : 0.0
      )
    );

    return saved;
  }
}
