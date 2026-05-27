// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.ProviderProfile;

/**
 * Assesses data completeness and quality for providers and offers.
 * Runs on every ingestion — structured gaps enable external outreach.
 *
 * References:
 *   Pipino et al. (2002) — measure at point of entry
 *   Wang & Strong (1996) — completeness > accuracy for consumers
 *
 */
public interface DataQualityService {

  DataQualityResult assess(ProviderProfile provider);
  DataQualityResult assess(ProjectOffer offer);
}
