// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

import bentech.app.applicationops.core.event.CaseCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Forwards CaseCompletedEvents to NATS JetStream.
 * Graceful degradation: if NATS is unavailable, events are logged.
 *
 */
@Component
public class CaseEventForwarder {

  private static final Logger log = LoggerFactory.getLogger(CaseEventForwarder.class);

  @Autowired(required = false)
  private EventBus eventBus;

  @EventListener
  public void onCaseCompleted(CaseCompletedEvent event) {
    log.info("Case completed: id={}, outcome={}, score={}",
      event.caseId(), event.outcome(), event.matchScore());

    if (eventBus != null && eventBus.isAvailable()) {
      eventBus.publish(NatsSubjects.CASE_COMPLETED, event);
    } else {
      log.debug("NATS not available — case event logged only");
    }
  }
}
