-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- V5: Match-First Architecture — decouple matching from Case
-- Allows matching runs to be scoped to ProjectOffer (before Case creation)

-- 1. Add project_offer_id to match_run (new column)
ALTER TABLE match_run
    ADD COLUMN IF NOT EXISTS project_offer_id UUID REFERENCES project_offer(id);

-- 2. Make case_id nullable on match_run (matching can happen without a Case)
ALTER TABLE match_run
    ALTER COLUMN case_id DROP NOT NULL;

-- 3. Make case_id nullable on match_result
ALTER TABLE match_result
    ALTER COLUMN case_id DROP NOT NULL;

-- 4. Add project_offer_id to match_result for direct offer-scoped queries
ALTER TABLE match_result
    ADD COLUMN IF NOT EXISTS project_offer_id UUID REFERENCES project_offer(id);

-- 5. New indexes for offer-scoped matching queries
CREATE INDEX IF NOT EXISTS idx_match_run_offer ON match_run (project_offer_id);
CREATE INDEX IF NOT EXISTS idx_match_result_offer ON match_result (project_offer_id);
CREATE INDEX IF NOT EXISTS idx_match_result_offer_score ON match_result (project_offer_id, overall_score DESC);
