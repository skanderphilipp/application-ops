// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import bentech.app.applicationops.core.domain.SourceDocument;
import bentech.app.applicationops.core.event.DocumentUploadedEvent;
import bentech.app.applicationops.core.service.SourceDocumentService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Source Document Upload — multipart file ingest with graceful MinIO fallback.
 *
 * <p>POST /api/v1/source-documents/upload:
 * <ul>
 *   <li>Stores file in MinIO via S3ObjectStorage when available</li>
 *   <li>Falls back to local storage when MinIO not configured</li>
 *   <li>Creates SourceDocument entity</li>
 *   <li>Publishes DocumentUploadedEvent for downstream NATS forwarding</li>
 *   <li>Accepts optional {@code sourceType} param to bypass auto-detection (e.g. CASE_STUDY)</li>
 * </ul>
 *
 */
@RestController
@RequestMapping("/api/v1/source-documents")
public class SourceDocumentController {

  private static final Logger log = LoggerFactory.getLogger(
    SourceDocumentController.class
  );
  private final SourceDocumentService documentService;
  private final ApplicationEventPublisher eventPublisher;

  @Value("${app.storage.local-dir:./uploads}")
  private String localDir;

  public SourceDocumentController(
    SourceDocumentService documentService,
    ApplicationEventPublisher eventPublisher
  ) {
    this.documentService = documentService;
    this.eventPublisher = eventPublisher;
  }

  @PostMapping("/upload")
  public ResponseEntity<Map<String, Object>> upload(
    @RequestParam("file") MultipartFile file,
    @RequestParam(value = "ownerType", defaultValue = "case") String ownerType,
    @RequestParam(value = "ownerId", required = false) String ownerId,
    @RequestParam(
      value = "sourceType",
      required = false
    ) String explicitSourceType
  ) {
    if (file.isEmpty()) {
      return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
    }

    UUID resolvedOwnerId =
      ownerId != null ? UUID.fromString(ownerId) : UUID.randomUUID();
    String originalFilename = file.getOriginalFilename();
    String contentType = file.getContentType();
    String sourceType =
      explicitSourceType != null && !explicitSourceType.isBlank()
        ? explicitSourceType.toUpperCase()
        : detectSourceType(originalFilename, contentType);

    SourceDocument doc;
    try {
      byte[] fileBytes = file.getBytes();
      // Try MinIO upload first; fall back to local storage on failure
      try {
        doc = documentService.uploadFile(
          ownerType,
          resolvedOwnerId,
          sourceType,
          fileBytes,
          originalFilename,
          contentType
        );
        log.info("Uploaded to MinIO: {}", doc.getId());
      } catch (Exception e) {
        log.warn(
          "MinIO upload failed — falling back to local storage: {}",
          e.getMessage()
        );
        doc = storeLocally(
          ownerType,
          resolvedOwnerId,
          sourceType,
          originalFilename,
          contentType,
          fileBytes
        );
      }
    } catch (IOException e) {
      log.error("Failed to read uploaded file", e);
      return ResponseEntity.internalServerError().body(
        Map.of("error", "Failed to read file: " + e.getMessage())
      );
    }

    // Publish event for downstream document.parse pipeline
    publishDocumentUploaded(doc);

    return ResponseEntity.ok(
      Map.of(
        "documentId",
        doc.getId().toString(),
        "originalFilename",
        doc.getOriginalFilename(),
        "sourceType",
        doc.getSourceType(),
        "fileUrl",
        doc.getFileUrl() != null ? doc.getFileUrl() : "local",
        "extractionStatus",
        doc.getExtractionStatus()
      )
    );
  }

  // ─── Graceful local fallback ─────────────────────────────

  private SourceDocument storeLocally(
    String ownerType,
    UUID ownerId,
    String sourceType,
    String originalFilename,
    String contentType,
    byte[] fileBytes
  ) throws IOException {
    Path dir = Path.of(localDir, ownerType, ownerId.toString());
    Files.createDirectories(dir);
    Path filePath = dir.resolve(UUID.randomUUID() + "_" + originalFilename);
    Files.write(filePath, fileBytes);

    String rawTextSnippet =
      "Local file: " + filePath + " (" + fileBytes.length + " bytes)";

    // Use ingest for text-based storage with local reference
    var doc = documentService.ingest(
      ownerType,
      ownerId,
      sourceType,
      rawTextSnippet,
      originalFilename
    );
    // Override fileUrl with local path
    doc.setFileUrl(filePath.toAbsolutePath().toString());
    doc.setContentType(contentType);
    log.info("Stored locally: {}", filePath);
    return doc;
  }

  // ─── Event publishing ────────────────────────────────────

  private void publishDocumentUploaded(SourceDocument doc) {
    try {
      eventPublisher.publishEvent(
        new DocumentUploadedEvent(
          doc.getId(),
          doc.getOwnerType(),
          doc.getOwnerId(),
          doc.getOriginalFilename(),
          doc.getContentType(),
          doc.getFileUrl()
        )
      );
      log.debug("Published DocumentUploadedEvent: docId={}", doc.getId());
    } catch (Exception e) {
      log.warn("Failed to publish DocumentUploadedEvent: {}", e.getMessage());
    }
  }

  // ─── Helpers ─────────────────────────────────────────────

  /**
   * Erkennt den Dokumententyp anhand des Dateinamens.
   * Bei Bedarf kann der Type explizit via {@code sourceType}-Parameter
   * überschrieben werden — siehe {@link #upload}.
   */
  private String detectSourceType(String filename, String contentType) {
    if (filename == null) return "UNKNOWN";
    String lower = filename.toLowerCase();

    // Case studies / project documentation (detected by filename keywords)
    if (
      lower.contains("fallstudie") ||
      lower.contains("case_study") ||
      lower.contains("projektbericht") ||
      lower.contains("project_report")
    ) {
      if (lower.endsWith(".pdf")) return "CASE_STUDY_PDF";
      if (
        lower.endsWith(".docx") || lower.endsWith(".doc")
      ) return "CASE_STUDY_DOCX";
      return "CASE_STUDY";
    }

    // PDF: differentiate CV from generic
    if (lower.endsWith(".pdf")) {
      if (
        lower.contains("lebenslauf") ||
        lower.contains("cv") ||
        lower.contains("resume")
      ) {
        return "CV_PDF";
      }
      return "PDF";
    }
    if (lower.endsWith(".docx") || lower.endsWith(".doc")) return "CV_DOCX";
    if (
      lower.endsWith(".png") ||
      lower.endsWith(".jpg") ||
      lower.endsWith(".jpeg")
    ) return "IMAGE";
    if (lower.endsWith(".txt") || lower.endsWith(".md")) return "PLAIN_TEXT";
    return "BINARY";
  }
}
