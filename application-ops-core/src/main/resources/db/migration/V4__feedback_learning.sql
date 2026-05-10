-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- ============================================================
-- V4__feedback_learning.sql
-- Feedback Learning System — Human-in-the-Loop, no auto-actions
-- References: Sculley 2014, Munro 2020, Breck 2017, Amershi 2019
-- ============================================================

CREATE TABLE feedback_item (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES app_case(id),
    outcome VARCHAR(16) NOT NULL,
    primary_reason VARCHAR(64),
    missing_skills TEXT[],
    overclaimed_skills TEXT[],
    rating INTEGER CHECK (rating >= 1 AND rating <= 5),
    comment TEXT,
    reviewer_id VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_feedback_case ON feedback_item (case_id);
CREATE INDEX idx_feedback_outcome ON feedback_item (outcome);
CREATE INDEX idx_feedback_reason ON feedback_item (primary_reason);

CREATE TABLE feedback_insight (
    id UUID PRIMARY KEY,
    insight_type VARCHAR(32) NOT NULL,
    skill_concept_id VARCHAR(128),
    count INTEGER NOT NULL DEFAULT 1,
    trend VARCHAR(16) DEFAULT 'stable',
    first_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_insight_type ON feedback_insight (insight_type);
CREATE UNIQUE INDEX idx_insight_skill ON feedback_insight (insight_type, skill_concept_id);
