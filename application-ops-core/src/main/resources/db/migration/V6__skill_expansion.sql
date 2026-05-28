-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- V6: Semantic Skill Expansion Cache
-- Stores LLM-expanded skill concept families for fast matching.

CREATE TABLE IF NOT EXISTS skill_expansion (
    skill_name VARCHAR(128) PRIMARY KEY,          -- normalized: "kubernetes"
    canonical_concept VARCHAR(128) NOT NULL,      -- "container_orchestration"
    aliases TEXT[] NOT NULL DEFAULT '{}',         -- ["k8s", "kube", "k3s"]
    related_skills TEXT[] NOT NULL DEFAULT '{}',  -- ["docker", "helm", "openshift"]
    transferable_to TEXT[] NOT NULL DEFAULT '{}', -- ["aws_ecs", "azure_aks"]
    transferability_scores DOUBLE PRECISION[],    -- [0.9, 0.85]
    source VARCHAR(32) NOT NULL DEFAULT 'LLM',    -- LLM, MANUAL, FEEDBACK
    usage_count INTEGER DEFAULT 1,
    last_used_at TIMESTAMPTZ DEFAULT NOW(),
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_skill_expansion_concept ON skill_expansion (canonical_concept);

-- Add provider_updated_at to match_result (version tracking from prior session)
ALTER TABLE match_result
    ADD COLUMN IF NOT EXISTS provider_updated_at TIMESTAMPTZ;
