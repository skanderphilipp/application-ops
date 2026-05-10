-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- ============================================================
-- V3__remove_cold_outreach.sql
-- Cold Outreach ist ein separater Service, nicht Teil der Engine.
-- Entfernt: lead_account, lead_contact, outreach_case, qualified_opportunity
-- Entfernt: FK-Referenzen in project_offer
-- ============================================================

-- Remove cold outreach tables (no data expected)
DROP TABLE IF EXISTS outreach_case CASCADE;
DROP TABLE IF EXISTS qualified_opportunity CASCADE;
DROP TABLE IF EXISTS lead_contact CASCADE;
DROP TABLE IF EXISTS lead_account CASCADE;

-- Clean up project_offer: remove cold outreach columns, add source_url
ALTER TABLE project_offer
  DROP COLUMN IF EXISTS qualified_opportunity_id,
  DROP COLUMN IF EXISTS lead_account_id,
  ADD COLUMN IF NOT EXISTS source_url VARCHAR(2048);
