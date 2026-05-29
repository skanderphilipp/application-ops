// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.workflow;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseOutcome;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.repository.CaseRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled Job für Timeout-Handling mit konfigurierbaren Timeouts pro Status
 * und Warning-Notifications vor Ablauf.
 *
 * <p>Timeouts sind pro {@link CaseStatus} konfigurierbar (in Tagen) via
 * {@code app.workflow.timeouts.<status>}. Eine Warning-Notification wird
 * {@code warningDaysBefore} Tage vor Ablauf ausgelöst.
 *
 * <p>Der Scheduler läuft täglich um 03:00 UTC und verarbeitet:
 * <ol>
 *   <li>Warning: Cases die kurz vor Timeout stehen → WARN-Log + Event</li>
 *   <li>Expiry: Cases die Timeout überschritten haben → Status-Wechsel</li>
 * </ol>
 *
 */
@Component
@ConfigurationProperties(prefix = "app.workflow")
public class ProcessTimeoutScheduler {

  private static final Logger log = LoggerFactory.getLogger(
    ProcessTimeoutScheduler.class
  );
  private final CaseRepository caseRepository;
  private final Clock clock;

  /**
   * Per-status timeout configuration (days).
   * Key = CaseStatus name, Value = timeout in days.
   * Populated from application.yml: app.workflow.timeouts.*
   */
  private Map<String, Integer> timeouts = Map.of(
    "SUBMITTED",
    30,
    "REVIEW",
    14,
    "MATCHING",
    7,
    "DOCUMENTING",
    21,
    "POSITIONING",
    7
  );

  /**
   * Days before expiry to emit a warning notification.
   */
  private int warningDaysBefore = 7;

  public ProcessTimeoutScheduler(CaseRepository caseRepository, Clock clock) {
    this.caseRepository = caseRepository;
    this.clock = clock;
  }

  // ─── Configuration Properties ──────────────────────────

  public Map<String, Integer> getTimeouts() {
    return timeouts;
  }

  public void setTimeouts(Map<String, Integer> timeouts) {
    this.timeouts = timeouts != null ? timeouts : Map.of();
    log.info(
      "Timeout configuration loaded: {} statuses configured",
      this.timeouts.size()
    );
  }

  public int getWarningDaysBefore() {
    return warningDaysBefore;
  }

  public void setWarningDaysBefore(int warningDaysBefore) {
    this.warningDaysBefore = warningDaysBefore;
  }

  // ─── Scheduled Execution ───────────────────────────────

  /**
   * Läuft täglich um 03:00 UTC.
   * Prüft alle konfigurierten Status auf Timeouts und Warning-Schwellen.
   */
  @Scheduled(cron = "0 0 3 * * ?")
  public void checkTimeouts() {
    log.info("Starting timeout check for {} statuses", timeouts.size());
    int expired = 0;
    int warned = 0;

    for (var entry : timeouts.entrySet()) {
      String statusName = entry.getKey();
      int timeoutDays = entry.getValue();
      CaseStatus status;
      try {
        status = CaseStatus.valueOf(statusName);
      } catch (IllegalArgumentException e) {
        log.warn("Unknown status in timeout config: {}", statusName);
        continue;
      }

      var cutoff = Instant.now(clock).minus(timeoutDays, ChronoUnit.DAYS);
      var warningCutoff = cutoff.plus(warningDaysBefore, ChronoUnit.DAYS);

      var cases = caseRepository.findByCaseTypeAndStatus(null, status);
      for (var c : cases) {
        Instant referenceTime = getReferenceTime(c, status);
        if (referenceTime == null) continue;

        if (referenceTime.isBefore(cutoff)) {
          // Past timeout → expire
          expireCase(c);
          expired++;
        } else if (
          referenceTime.isBefore(warningCutoff) && warningDaysBefore > 0
        ) {
          // Approaching timeout → warn
          long daysUntilExpiry = Duration.between(
            Instant.now(clock),
            referenceTime.plus(timeoutDays, ChronoUnit.DAYS)
          ).toDays();
          log.warn(
            "Case approaching timeout: caseId={}, status={}, daysUntilExpiry={}",
            c.getId(),
            status,
            daysUntilExpiry
          );
          warned++;
        }
      }
    }

    log.info("Timeout check complete: expired={}, warned={}", expired, warned);
  }

  /**
   * Manuell triggerbar via API: POST /api/v1/admin/process-timeouts
   */
  public int runNow() {
    checkTimeouts();
    return 0;
  }

  // ─── Internal ──────────────────────────────────────────

  private Instant getReferenceTime(Case c, CaseStatus status) {
    return switch (status) {
      case SUBMITTED -> c.getSubmittedAt() != null
        ? c.getSubmittedAt()
        : c.getCreatedAt();
      case REVIEW, DOCUMENTING, POSITIONING, MATCHING -> c.getCreatedAt();
      case APPROVED -> c.getCreatedAt();
      default -> null;
    };
  }

  private void expireCase(Case c) {
    c.setOutcome(CaseOutcome.EXPIRED);
    c.setClosedAt(Instant.now(clock));
    c.setStatus(CaseStatus.LOST);
    caseRepository.save(c);
    log.warn(
      "Case expired: caseId={}, status={}, createdAt={}",
      c.getId(),
      c.getStatus(),
      c.getCreatedAt()
    );
  }
}
