// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.event;

import bentech.app.applicationops.core.domain.enums.CaseOutcome;
import java.util.UUID;

/**
 * Fired when a Case reaches terminal state (WON, LOST, WITHDRAWN).
 * Integration layer forwards to NATS / external systems.
 *
 */
public record CaseCompletedEvent(UUID caseId, UUID offerId, UUID providerId,
                                  CaseOutcome outcome, double matchScore) {}
