-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- V8: Production Indexes for 100+ company scale
-- Adds critical missing indexes identified in production readiness audit.
-- All indexes use IF NOT EXISTS for idempotent deployment.

-- 1. app_case.provider_profile_id — the biggest production blocker.
-- Every case lookup by provider does a sequential scan without this.
CREATE INDEX IF NOT EXISTS idx_case_provider
    ON app_case (provider_profile_id);

-- 2. match_result.match_run_id — FK without index.
CREATE INDEX IF NOT EXISTS idx_match_result_run
    ON match_result (match_run_id);

-- 3. skill_evidence.evidence_item_ids uuid[] — GIN for array containment queries.
-- Required for: "find all skill_evidence rows that reference this evidence_item"
CREATE INDEX IF NOT EXISTS idx_skill_evidence_evidence_ids
    ON skill_evidence USING GIN (evidence_item_ids);

-- 4. evidence_item.related_skill_concept_ids text[] — GIN for reverse lookups.
-- Required for: "find all evidence items tagged with this skill concept"
CREATE INDEX IF NOT EXISTS idx_evidence_concept_ids
    ON evidence_item USING GIN (related_skill_concept_ids);

-- 5. provider_profile.past_case_ids uuid[] — GIN for history queries.
-- Required for: "find providers who worked on this case"
CREATE INDEX IF NOT EXISTS idx_provider_past_cases
    ON provider_profile USING GIN (past_case_ids);
