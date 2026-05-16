// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.nats.client.Connection;
import io.nats.client.JetStream;
import io.nats.client.JetStreamManagement;
import io.nats.client.Nats;
import io.nats.client.Options;
import io.nats.client.api.StreamConfiguration;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * NATS JetStream implementation of {@link EventBus}.
 * Graceful degradation: if NATS is unavailable, publish() is a no-op.
 *
 */
@Component
@ConditionalOnProperty(
  name = "nats.enabled",
  havingValue = "true",
  matchIfMissing = false
)
public class NatsEventBus implements EventBus {

  private static final Logger log = LoggerFactory.getLogger(NatsEventBus.class);
  private final ObjectMapper mapper = new ObjectMapper();

  private Connection connection;
  private JetStream jetStream;
  private JetStreamManagement jsm;

  public NatsEventBus(
    @Value("${nats.url:nats://localhost:4222}") String natsUrl,
    @Value("${nats.connection-name:application-ops}") String connectionName
  ) {
    try {
      var opts = new Options.Builder()
        .server(natsUrl)
        .connectionName(connectionName)
        .maxReconnects(10)
        .connectionTimeout(Duration.ofSeconds(5))
        .build();
      this.connection = Nats.connect(opts);
      this.jetStream = connection.jetStream();
      this.jsm = connection.jetStreamManagement();
      log.info("NATS connected: {}", natsUrl);
      ensureStreams();
    } catch (Exception e) {
      log.warn("NATS unavailable — events will be no-ops: {}", e.getMessage());
    }
  }

  private void ensureStreams() {
    try {
      ensureStream(
        NatsSubjects.STREAM_DOCUMENTS,
        NatsSubjects.DOCUMENT_PARSE,
        NatsSubjects.DOCUMENT_PARSED
      );
      ensureStream(
        NatsSubjects.STREAM_ARTIFACTS,
        NatsSubjects.ARTIFACT_RENDER,
        NatsSubjects.ARTIFACT_RENDERED
      );
      ensureStream(
        NatsSubjects.STREAM_CASES,
        NatsSubjects.CASE_STATUS_CHANGED,
        NatsSubjects.CASE_COMPLETED
      );
    } catch (Exception e) {
      log.warn("Failed to ensure NATS streams: {}", e.getMessage());
    }
  }

  private void ensureStream(String streamName, String... subjects) {
    try {
      jsm.getStreamInfo(streamName);
    } catch (Exception e) {
      try {
        jsm.addStream(
          StreamConfiguration.builder()
            .name(streamName)
            .subjects(subjects)
            .storageType(io.nats.client.api.StorageType.Memory)
            .build()
        );
        log.info(
          "Created NATS stream: {} with subjects {}",
          streamName,
          List.of(subjects)
        );
      } catch (Exception e2) {
        log.warn("Failed to create stream {}: {}", streamName, e2.getMessage());
      }
    }
  }

  @Override
  public void publish(String subject, Object payload) {
    if (jetStream == null) return;
    CompletableFuture.runAsync(() -> {
      try {
        byte[] data = mapper.writeValueAsBytes(
          payload != null ? payload : Map.of()
        );
        var ack = jetStream.publish(subject, data);
        log.debug("NATS published to {}: seq={}", subject, ack.getSeqno());
      } catch (Exception e) {
        log.error("NATS publish failed to {}: {}", subject, e.getMessage());
      }
    });
  }

  @Override
  public boolean isAvailable() {
    return (
      connection != null &&
      connection.getStatus() == Connection.Status.CONNECTED
    );
  }

  @PreDestroy
  public void close() {
    try {
      if (connection != null) connection.close();
      log.info("NATS connection closed");
    } catch (Exception e) {
      log.warn("Error closing NATS: {}", e.getMessage());
    }
  }
}
