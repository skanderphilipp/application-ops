// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Published when a new ProviderProfile is created.
 * Triggers reverse-matching against active offers.
 */
public record ProviderProfileCreatedEvent(UUID providerId, String providerType, Instant createdAt) {}
