// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.SourceDocument;
import bentech.app.applicationops.core.repository.SourceDocumentRepository;
import bentech.app.applicationops.core.storage.ObjectStorageClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verwaltet SourceDocuments — Rohmaterial wie CV-PDFs, Projekttexte, E-Mails.
 *
 * <p>Binary files (PDF, DOCX, images) are stored in S3-compatible object storage
 * (MinIO for dev, AWS S3 for production) via {@link ObjectStorageClient}.
 * Text content is extracted and stored inline for AI processing.
 *
 * <p>Graceful degradation: if no ObjectStorageClient is configured,
 * plaintext ingestion still works; binary uploads require storage.
 *
 */
@Service
@Transactional
public class SourceDocumentService {

  private static final Logger log = LoggerFactory.getLogger(
    SourceDocumentService.class
  );
  private final SourceDocumentRepository repository;
  private final ObjectStorageClient storage;

  @Value("${app.storage.s3.bucket:application-ops}")
  private String bucketName;

  public SourceDocumentService(
    SourceDocumentRepository repository,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) ObjectStorageClient storage
  ) {
    this.repository = repository;
    this.storage = storage;
    log.info(
      "SourceDocumentService ready — ObjectStorage: {}",
      storage != null ? "available" : "unavailable (text-only mode)"
    );
  }

  /** Plaintext ingestion with deduplication. */
  public SourceDocument ingest(
    String ownerType,
    UUID ownerId,
    String sourceType,
    String rawText,
    String originalFilename
  ) {
    String hash = sha256(rawText);
    var existing = repository.findByOwnerTypeAndOwnerId(ownerType, ownerId);
    var duplicate = existing
      .stream()
      .filter(d -> hash.equals(d.getContentHash()))
      .findFirst();
    if (duplicate.isPresent()) {
      log.info("Duplicate source document skipped: hash={}", hash);
      return duplicate.get();
    }
    var doc = new SourceDocument()
      .setOwnerType(ownerType)
      .setOwnerId(ownerId)
      .setSourceType(sourceType)
      .setRawText(rawText)
      .setOriginalFilename(originalFilename)
      .setContentHash(hash)
      .setExtractionStatus("PENDING");
    log.info("Ingested source document: type={}, hash={}", sourceType, hash);
    return repository.save(doc);
  }

  /**
   * Uploads a binary file to S3-compatible object storage.
   * Works with MinIO (dev) and AWS S3 (production) — just change the endpoint.
   */
  public SourceDocument uploadFile(
    String ownerType,
    UUID ownerId,
    String sourceType,
    byte[] fileBytes,
    String originalFilename,
    String contentType
  ) {
    if (storage == null || !storage.isAvailable()) {
      throw new IllegalStateException(
        "Object storage is not configured. Set app.storage.s3.* properties."
      );
    }
    String contentHash = sha256(
      new String(fileBytes, StandardCharsets.ISO_8859_1)
    );

    // Deduplication
    var existing = repository.findByOwnerTypeAndOwnerId(ownerType, ownerId);
    var duplicate = existing
      .stream()
      .filter(d -> contentHash.equals(d.getContentHash()))
      .findFirst();
    if (duplicate.isPresent()) {
      log.info("Duplicate file skipped: hash={}", contentHash);
      return duplicate.get();
    }

    String ext = extractExtension(originalFilename);
    String objectKey = String.format(
      "%s/%s/%s%s",
      ownerType,
      ownerId,
      contentHash,
      ext
    );
    String storagePath = storage.upload(objectKey, fileBytes, contentType);

    var doc = new SourceDocument()
      .setOwnerType(ownerType)
      .setOwnerId(ownerId)
      .setSourceType(sourceType)
      .setOriginalFilename(originalFilename)
      .setContentType(contentType)
      .setFileUrl(storagePath)
      .setContentHash(contentHash)
      .setExtractionStatus("PENDING");
    log.info(
      "Uploaded to object storage: key={}, size={}",
      objectKey,
      fileBytes.length
    );
    return repository.save(doc);
  }

  /** Downloads file bytes from object storage. */
  public byte[] downloadFile(UUID docId) {
    if (storage == null) throw new IllegalStateException(
      "Object storage is not configured"
    );
    var doc = repository
      .findById(docId)
      .orElseThrow(() ->
        new IllegalArgumentException("SourceDocument not found: " + docId)
      );
    if (doc.getFileUrl() == null) throw new IllegalStateException(
      "SourceDocument has no fileUrl: " + docId
    );
    return storage.download(extractObjectKey(doc.getFileUrl()));
  }

  @Transactional(readOnly = true)
  public List<SourceDocument> findByOwner(String ownerType, UUID ownerId) {
    return repository.findByOwnerTypeAndOwnerId(ownerType, ownerId);
  }

  @Transactional(readOnly = true)
  public Optional<SourceDocument> findById(UUID id) {
    return repository.findById(id);
  }

  public void markExtracted(UUID id) {
    var doc = repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("SourceDocument not found: " + id)
      );
    doc.setExtractionStatus("EXTRACTED");
    repository.save(doc);
  }

  // ─── Helpers ───────────────────────────────────────────

  private String extractObjectKey(String storagePath) {
    // "bucket/ownerType/ownerId/hash.ext" → "ownerType/ownerId/hash.ext"
    int slash = storagePath.indexOf('/');
    return slash >= 0 ? storagePath.substring(slash + 1) : storagePath;
  }

  private String extractExtension(String filename) {
    if (filename == null) return "";
    int dot = filename.lastIndexOf('.');
    return dot >= 0 ? filename.substring(dot) : "";
  }

  private String sha256(String input) {
    try {
      var md = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(
        md.digest(input.getBytes(StandardCharsets.UTF_8))
      );
    } catch (NoSuchAlgorithmException e) {
      throw new RuntimeException(e);
    }
  }
}
