-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- V7: Rename skill_expansion to skill_concept
-- Aligns naming with domain terminology: "normalization" not "expansion"
-- Idempotent: handles case where rename was already applied manually

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_class WHERE relname = 'skill_expansion' AND relkind = 'r') THEN
    ALTER TABLE skill_expansion RENAME TO skill_concept;
  END IF;
END $$;

ALTER INDEX IF EXISTS idx_skill_expansion_concept RENAME TO idx_skill_concept_concept;
