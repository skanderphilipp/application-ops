// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.event;

import java.util.List;
import java.util.UUID;

/**
 * Published when a provider has been matched against offers.
 * Enables symmetric matching: both "offer → providers" and "provider → offers".
 */
public record ProviderMatchedEvent(
    UUID providerId,
    int matchingOfferCount,
    List<UUID> topOfferIds
) {}
