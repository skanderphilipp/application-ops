// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

import bentech.app.applicationops.core.event.DocumentUploadedEvent;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Forwards {@link DocumentUploadedEvent} to NATS {@code document.parse}
 * so downstream document parsing pipelines can process the file.
 *
 * <p>Graceful degradation: if NATS is unavailable, the event is logged only.
 *
 */
@Component
public class DocumentUploadedListener {

  private static final Logger log = LoggerFactory.getLogger(
    DocumentUploadedListener.class
  );

  @Autowired(required = false)
  private EventBus eventBus;

  @EventListener
  public void onDocumentUploaded(DocumentUploadedEvent event) {
    log.info(
      "Document uploaded: id={}, filename={}, ownerType={}",
      event.documentId(),
      event.originalFilename(),
      event.ownerType()
    );

    if (eventBus != null && eventBus.isAvailable()) {
      // Strip bucket prefix from fileUrl to get the MinIO object key
      // fileUrl format: "bucket/ownerType/ownerId/hash.ext"
      String minioObject = extractObjectKey(event.fileUrl());
      eventBus.publish(
        NatsSubjects.DOCUMENT_PARSE,
        Map.of(
          "documentId",
          event.documentId().toString(),
          "originalFilename",
          event.originalFilename(),
          "contentType",
          event.contentType(),
          "minioObject",
          minioObject
        )
      );
      log.debug(
        "Published document.parse for docId={}, minioObject={}",
        event.documentId(),
        minioObject
      );
    } else {
      log.debug("NATS not available — document upload event logged only");
    }
  }

  /**
   * Strips the bucket prefix from a storage path like
   * "bucket/ownerType/ownerId/hash.ext" → "ownerType/ownerId/hash.ext".
   */
  private String extractObjectKey(String fileUrl) {
    if (fileUrl == null) return "";
    int slash = fileUrl.indexOf('/');
    return slash >= 0 ? fileUrl.substring(slash + 1) : fileUrl;
  }
}
