// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Fallback EventBus — logs events instead of publishing.
 * Aktiv wenn kein NATS/RabbitMQ/Kafka konfiguriert ist.
 *
 */
@Component
@ConditionalOnMissingBean(EventBus.class)
public class LoggingEventBus implements EventBus {

  private static final Logger log = LoggerFactory.getLogger(LoggingEventBus.class);

  @Override
  public void publish(String subject, Object payload) {
    log.info("[EVENT] {} → {}", subject, payload);
  }

  @Override
  public boolean isAvailable() {
    return true; // Always available — just logs
  }
}
