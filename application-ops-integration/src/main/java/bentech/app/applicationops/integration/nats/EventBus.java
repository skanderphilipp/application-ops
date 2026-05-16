// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

/**
 * Event Bus abstraction — publish/subscribe messaging.
 * Implementations: NATS JetStream, RabbitMQ, Kafka, or in-memory for testing.
 *
 */
public interface EventBus {

  /** Publish an event asynchronously. Non-blocking, fire-and-forget. */
  void publish(String subject, Object payload);

  /** Check if the event bus is connected and operational. */
  boolean isAvailable();
}
