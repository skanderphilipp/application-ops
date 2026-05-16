// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

import bentech.app.applicationops.core.repository.SourceDocumentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * Subscribes to NATS {@code document.parsed} and updates the SourceDocument
 * with extracted text from the document parsing pipeline.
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
public class DocumentParsedSubscriber {

  private static final Logger log = LoggerFactory.getLogger(
    DocumentParsedSubscriber.class
  );
  private final SourceDocumentRepository documentRepository;
  private final ObjectMapper mapper = new ObjectMapper();
  private Connection connection;
  private Dispatcher dispatcher;

  public DocumentParsedSubscriber(
    SourceDocumentRepository documentRepository,
    @Value("${nats.url:nats://localhost:4222}") String natsUrl,
    @Value("${nats.connection-name:application-ops}") String connectionName
  ) {
    this.documentRepository = documentRepository;
    try {
      var opts = new Options.Builder()
        .server(natsUrl)
        .connectionName(connectionName + "-doc-sub")
        .maxReconnects(10)
        .connectionTimeout(Duration.ofSeconds(5))
        .build();
      this.connection = Nats.connect(opts);
      this.dispatcher = connection.createDispatcher(msg -> {
        String body = new String(msg.getData());
        log.info("Received document.parsed: {}", body);
        try {
          handleParsedDocument(body);
        } catch (Exception e) {
          log.error("Failed to handle document.parsed: {}", e.getMessage());
        }
      });
      dispatcher.subscribe(NatsSubjects.DOCUMENT_PARSED);
      log.info(
        "DocumentParsedSubscriber active — listening on {}",
        NatsSubjects.DOCUMENT_PARSED
      );
    } catch (Exception e) {
      log.warn(
        "NATS unavailable — DocumentParsedSubscriber disabled: {}",
        e.getMessage()
      );
    }
  }

  @SuppressWarnings("unchecked")
  private void handleParsedDocument(String body) throws Exception {
    var payload = mapper.readValue(body, Map.class);
    String documentIdStr = (String) payload.get("documentId");
    String extractedText = (String) payload.getOrDefault(
      "markdown",
      payload.get("extractedText")
    );
    String status = (String) payload.getOrDefault("status", "PARSED");

    if (documentIdStr == null) {
      log.warn("document.parsed missing documentId in payload");
      return;
    }
    UUID documentId = UUID.fromString(documentIdStr);
    var doc = documentRepository.findById(documentId).orElse(null);
    if (doc == null) {
      log.warn("document.parsed for unknown document: {}", documentId);
      return;
    }

    if (extractedText != null && !extractedText.isBlank()) {
      doc.setRawText(extractedText);
      log.info(
        "Updated SourceDocument {} with extracted text ({} chars)",
        documentId,
        extractedText.length()
      );
    }
    doc.setExtractionStatus(status);
    documentRepository.save(doc);
    log.info("SourceDocument {} extraction status: {}", documentId, status);
  }

  @PreDestroy
  public void close() {
    try {
      if (dispatcher != null) dispatcher.unsubscribe(
        NatsSubjects.DOCUMENT_PARSED
      );
      if (connection != null) connection.close();
      log.info("DocumentParsedSubscriber closed");
    } catch (Exception e) {
      log.warn("Error closing DocumentParsedSubscriber: {}", e.getMessage());
    }
  }
}
