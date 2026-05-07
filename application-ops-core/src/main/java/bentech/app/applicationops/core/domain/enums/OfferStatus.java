// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain.enums;

public enum OfferStatus {
  NEW, // just ingested, not yet scored
  MATCHABLE, // ≥1 provider above threshold — visible in CRM
  NO_MATCH, // scored, no provider above threshold — hidden from CRM
  IRRELEVANT, // human-dismissed — never re-match, never show in CRM
  ANALYZING,
  MATCHING,
  IN_PROGRESS,
  WON,
  LOST,
}
