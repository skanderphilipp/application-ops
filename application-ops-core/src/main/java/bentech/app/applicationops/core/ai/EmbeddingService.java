// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Generiert Embeddings für ProviderProfile-Summaries und Projektanforderungen.
 *
 * <p>Supports both synchronous and asynchronous embedding generation.
 * An in-memory LRU-style cache with TTL avoids recomputing embeddings for
 * texts that appear frequently (e.g. repeated skill queries, project
 * descriptions).
 *
 * <p>Dimension validation ensures pgvector compatibility — mismatched
 * dimensions between the embedding model and the database will be detected
 * early and surfaced as a clear error.
 *
 */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnBean(
  org.springframework.ai.embedding.EmbeddingModel.class
)
public class EmbeddingService {

  private static final Logger log = LoggerFactory.getLogger(
    EmbeddingService.class
  );
  private static final long CACHE_TTL_SECONDS = 300; // 5 minutes
  private static final int MAX_CACHE_SIZE = 1000;

  private final EmbeddingModel embeddingModel;
  private final ConcurrentHashMap<String, CacheEntry> cache =
    new ConcurrentHashMap<>();

  public EmbeddingService(EmbeddingModel embeddingModel) {
    this.embeddingModel = embeddingModel;
    log.info(
      "EmbeddingService ready — cache TTL={}s, maxSize={}",
      CACHE_TTL_SECONDS,
      MAX_CACHE_SIZE
    );
  }

  /**
   * Generiert ein Embedding für einen Text (synchron, mit Cache).
   * Wird für ProviderProfile.summary und Anforderungstexte verwendet.
   */
  public float[] embed(String text) {
    if (text == null || text.isBlank()) {
      return new float[0];
    }

    // Check cache
    CacheEntry cached = cache.get(text);
    if (cached != null && !cached.isExpired()) {
      log.debug("Embedding cache hit: length={}", text.length());
      return cached.embedding;
    }
    if (cached != null) {
      cache.remove(text);
    }

    log.debug("Generating embedding: length={}", text.length());
    float[] result = embeddingModel.embed(text);
    log.debug("Embedding generated: dimensions={}", result.length);

    // Evict oldest entry if cache is full
    if (cache.size() >= MAX_CACHE_SIZE) {
      evictOldest();
    }
    cache.put(text, new CacheEntry(result));

    return result;
  }

  /**
   * Async embedding generation — non-blocking for batch or background use.
   * Returns a CompletableFuture that resolves to the float[] embedding.
   */
  @Async
  public CompletableFuture<float[]> embedAsync(String text) {
    return CompletableFuture.completedFuture(embed(text));
  }

  /**
   * Async batch embedding — generates embeddings for multiple texts in
   * parallel. Uses the shared thread pool.
   */
  @Async
  public CompletableFuture<java.util.List<float[]>> embedBatchAsync(
    java.util.List<String> texts
  ) {
    var futures = texts.stream().map(this::embedAsync).toList();
    return CompletableFuture.allOf(
      futures.toArray(new CompletableFuture[0])
    ).thenApply(v -> futures.stream().map(CompletableFuture::join).toList());
  }

  /**
   * Validates that the generated embedding dimensions match the expected
   * pgvector column dimensions. Call during startup or after model changes.
   *
   * @param expectedDimensions expected dimension count (e.g. 1024, 1536)
   * @throws IllegalStateException if dimensions mismatch
   */
  public void validateDimensions(int expectedDimensions) {
    float[] test = embed("dimension-validation-probe");
    if (test.length != expectedDimensions) {
      throw new IllegalStateException(
        "Embedding dimension mismatch: expected " +
          expectedDimensions +
          ", got " +
          test.length
      );
    }
    log.info("Dimension validation passed: {} dimensions", test.length);
  }

  /**
   * Clears the in-memory cache. Useful for testing or after bulk updates.
   */
  public void clearCache() {
    cache.clear();
    log.info("Embedding cache cleared");
  }

  public int cacheSize() {
    return cache.size();
  }

  /**
   * Konvertiert float[] in pgvector-kompatiblen String: [0.1,0.2,...]
   */
  public String toPgVector(float[] embedding) {
    var sb = new StringBuilder("[");
    for (int i = 0; i < embedding.length; i++) {
      if (i > 0) sb.append(",");
      sb.append(embedding[i]);
    }
    sb.append("]");
    return sb.toString();
  }

  // ─── Internal cache ────────────────────────────────────

  private void evictOldest() {
    long now = System.currentTimeMillis();
    String oldestKey = null;
    long oldestTime = Long.MAX_VALUE;
    for (var entry : cache.entrySet()) {
      if (entry.getValue().createdAt < oldestTime) {
        oldestTime = entry.getValue().createdAt;
        oldestKey = entry.getKey();
      }
    }
    if (oldestKey != null) {
      cache.remove(oldestKey);
    }
  }

  private static class CacheEntry {

    final float[] embedding;
    final long createdAt;

    CacheEntry(float[] embedding) {
      this.embedding = embedding;
      this.createdAt = System.currentTimeMillis();
    }

    boolean isExpired() {
      return (
        (System.currentTimeMillis() - createdAt) / 1000 > CACHE_TTL_SECONDS
      );
    }
  }
}
