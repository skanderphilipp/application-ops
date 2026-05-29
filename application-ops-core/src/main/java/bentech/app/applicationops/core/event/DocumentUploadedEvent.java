// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.event;

import java.util.UUID;

/**
 * Fired when a source document is uploaded.
 * Integration layer forwards to NATS document.parse pipeline.
 *
 */
public record DocumentUploadedEvent(
  UUID documentId,
  String ownerType,
  UUID ownerId,
  String originalFilename,
  String contentType,
  String fileUrl
) {}
