// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.storage;

/**
 * Object Storage abstraction — S3-compatible.
 * Implementations: MinIO (S3), AWS S3, GCS, Azure Blob.
 *
 */
public interface ObjectStorageClient {
  /** Upload object, returns storage path (bucket/objectName). */
  String upload(String objectName, byte[] data, String contentType);

  /** Download object as bytes. */
  byte[] download(String objectName);

  /** Generate a pre-signed URL (default 7 days expiry). */
  String presignedUrl(String objectName);

  /** Check if storage is reachable. */
  boolean isAvailable();
}
