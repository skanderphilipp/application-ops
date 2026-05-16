// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.storage;

import bentech.app.applicationops.core.storage.ObjectStorageClient;
import io.minio.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * S3-compatible Object Storage via MinIO client.
 * Works with MinIO (dev), AWS S3 (production), Ceph, Garage, etc.
 *
 * <p>Configuration:
 * <pre>
 * app.storage.s3.enabled=true
 * app.storage.s3.endpoint=http://localhost:9000    # MinIO dev
 * app.storage.s3.endpoint=https://s3.eu-central-1.amazonaws.com  # AWS S3 prod
 * app.storage.s3.access-key=${STORAGE_ACCESS_KEY}
 * app.storage.s3.secret-key=${STORAGE_SECRET_KEY}
 * app.storage.s3.bucket=application-ops
 * </pre>
 *
 */
@Component
@ConditionalOnProperty(name = "app.storage.s3.enabled", havingValue = "true")
public class S3ObjectStorage implements ObjectStorageClient {

  private static final Logger log = LoggerFactory.getLogger(
    S3ObjectStorage.class
  );
  private final MinioClient client;
  private final String bucket;

  public S3ObjectStorage(
    @Value("${app.storage.s3.endpoint}") String endpoint,
    @Value("${app.storage.s3.access-key}") String accessKey,
    @Value("${app.storage.s3.secret-key}") String secretKey,
    @Value("${app.storage.s3.bucket:application-ops}") String bucket
  ) {
    this.bucket = bucket;
    try {
      this.client = MinioClient.builder()
        .endpoint(endpoint)
        .credentials(accessKey, secretKey)
        .build();
      ensureBucket();
      log.info(
        "S3 storage connected: endpoint={}, bucket={}",
        endpoint,
        bucket
      );
    } catch (Exception e) {
      throw new IllegalStateException(
        "Failed to connect to S3 storage: " + e.getMessage(),
        e
      );
    }
  }

  private void ensureBucket() throws Exception {
    if (
      !client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())
    ) {
      client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
      log.info("Created bucket: {}", bucket);
    }
  }

  @Override
  public String upload(String objectName, byte[] data, String contentType) {
    try {
      client.putObject(
        PutObjectArgs.builder()
          .bucket(bucket)
          .object(objectName)
          .stream(new ByteArrayInputStream(data), data.length, -1)
          .contentType(contentType)
          .build()
      );
      String path = bucket + "/" + objectName;
      log.debug("S3 upload: {} ({} bytes)", path, data.length);
      return path;
    } catch (Exception e) {
      throw new RuntimeException("S3 upload failed: " + objectName, e);
    }
  }

  @Override
  public byte[] download(String objectName) {
    try (
      InputStream stream = client.getObject(
        GetObjectArgs.builder().bucket(bucket).object(objectName).build()
      )
    ) {
      return stream.readAllBytes();
    } catch (Exception e) {
      throw new RuntimeException("S3 download failed: " + objectName, e);
    }
  }

  @Override
  public String presignedUrl(String objectName) {
    try {
      return client.getPresignedObjectUrl(
        GetPresignedObjectUrlArgs.builder()
          .bucket(bucket)
          .object(objectName)
          .expiry(7 * 24 * 60 * 60)
          .method(io.minio.http.Method.GET)
          .build()
      );
    } catch (Exception e) {
      throw new RuntimeException("Presigned URL failed: " + objectName, e);
    }
  }

  @Override
  public boolean isAvailable() {
    try {
      return client.bucketExists(
        BucketExistsArgs.builder().bucket(bucket).build()
      );
    } catch (Exception e) {
      return false;
    }
  }
}
