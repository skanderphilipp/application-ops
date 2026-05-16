// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

import bentech.app.applicationops.core.repository.StructuredArtifactRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Nats;
import io.nats.client.Options;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Subscribes to NATS {@code artifact.rendered} and updates the
 * StructuredArtifact with the render URL from the rendering pipeline.
 *
 * <p>Graceful degradation: if NATS is unavailable, this subscriber is a no-op.
 *
 */
@Component
@ConditionalOnProperty(
  name = "nats.enabled",
  havingValue = "true",
  matchIfMissing = false
)
public class RenderResultSubscriber {

  private static final Logger log = LoggerFactory.getLogger(
    RenderResultSubscriber.class
  );
  private final StructuredArtifactRepository artifactRepository;
  private final ObjectMapper mapper = new ObjectMapper();
  private Connection connection;
  private Dispatcher dispatcher;

  public RenderResultSubscriber(
    StructuredArtifactRepository artifactRepository,
    @Value("${nats.url:nats://localhost:4222}") String natsUrl,
    @Value("${nats.connection-name:application-ops}") String connectionName
  ) {
    this.artifactRepository = artifactRepository;
    try {
      var opts = new Options.Builder()
        .server(natsUrl)
        .connectionName(connectionName + "-render-sub")
        .maxReconnects(10)
        .connectionTimeout(Duration.ofSeconds(5))
        .build();
      this.connection = Nats.connect(opts);
      this.dispatcher = connection.createDispatcher(msg -> {
        String body = new String(msg.getData());
        log.info("Received artifact.rendered: {}", body);
        try {
          handleRenderedArtifact(body);
        } catch (Exception e) {
          log.error("Failed to handle artifact.rendered: {}", e.getMessage());
        }
      });
      dispatcher.subscribe(NatsSubjects.ARTIFACT_RENDERED);
      log.info(
        "RenderResultSubscriber active — listening on {}",
        NatsSubjects.ARTIFACT_RENDERED
      );
    } catch (Exception e) {
      log.warn(
        "NATS unavailable — RenderResultSubscriber disabled: {}",
        e.getMessage()
      );
    }
  }

  private void handleRenderedArtifact(String body) throws Exception {
    var payload = mapper.readValue(body, Map.class);
    String artifactIdStr = (String) payload.get("artifactId");
    String renderUrl = (String) payload.get("renderUrl");
    if (artifactIdStr == null) {
      log.warn("artifact.rendered missing artifactId in payload");
      return;
    }
    UUID artifactId = UUID.fromString(artifactIdStr);
    var artifact = artifactRepository.findById(artifactId).orElse(null);
    if (artifact == null) {
      log.warn("artifact.rendered for unknown artifact: {}", artifactId);
      return;
    }

    // Store render URL in artifact data / metadata
    if (renderUrl != null) {
      try {
        var dataNode = mapper.readTree(artifact.getData());
        var updated = JsonNodeFactory.instance.objectNode();
        dataNode
          .fieldNames()
          .forEachRemaining(f -> updated.set(f, dataNode.get(f)));
        updated.put("renderUrl", renderUrl);
        artifact.setData(mapper.writeValueAsString(updated));
        artifactRepository.save(artifact);
        log.info(
          "Updated artifact {} with renderUrl: {}",
          artifactId,
          renderUrl
        );
      } catch (Exception e) {
        log.warn(
          "Could not update artifact data with renderUrl: {}",
          e.getMessage()
        );
      }
    } else {
      log.info("artifact.rendered acknowledged for artifactId={}", artifactId);
    }
  }

  @PreDestroy
  public void close() {
    try {
      if (dispatcher != null) dispatcher.unsubscribe(
        NatsSubjects.ARTIFACT_RENDERED
      );
      if (connection != null) connection.close();
      log.info("RenderResultSubscriber closed");
    } catch (Exception e) {
      log.warn("Error closing RenderResultSubscriber: {}", e.getMessage());
    }
  }
}
