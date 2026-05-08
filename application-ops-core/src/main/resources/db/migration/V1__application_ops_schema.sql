-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- ============================================================
-- V1__application_ops_schema.sql
-- ApplicationOps Engine — Initial Schema
-- ============================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- ============================================================
-- Provider Profile
-- ============================================================
CREATE TABLE provider_profile (
    id UUID PRIMARY KEY,
    type VARCHAR(32) NOT NULL,
    -- Person
    full_name VARCHAR(255),
    "current_role" VARCHAR(255),
    seniority VARCHAR(32),
    skills TEXT[],
    certifications TEXT[],
    years_of_experience INTEGER,
    -- Company
    company_name VARCHAR(255),
    company_description TEXT,
    company_website VARCHAR(512),
    team_size INTEGER,
    service_categories TEXT[],
    industries TEXT[],
    -- Common
    summary TEXT NOT NULL,
    tags TEXT[],
    past_case_ids UUID[],
    metadata JSONB DEFAULT '{}',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    embedding VECTOR(1536),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_provider_embedding ON provider_profile
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

CREATE INDEX idx_provider_type ON provider_profile (type);
CREATE INDEX idx_provider_status ON provider_profile (status);

-- ============================================================
-- Lead Account & Contact (Phase 3 — Cold Outreach)
-- ============================================================
CREATE TABLE lead_account (
    id UUID PRIMARY KEY,
    company_name VARCHAR(255) NOT NULL,
    industry VARCHAR(128),
    website VARCHAR(512),
    linkedin_url VARCHAR(512),
    source VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    enrichment JSONB DEFAULT '{}',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE lead_contact (
    id UUID PRIMARY KEY,
    lead_account_id UUID NOT NULL REFERENCES lead_account(id),
    full_name VARCHAR(255) NOT NULL,
    role VARCHAR(128),
    email VARCHAR(255),
    phone VARCHAR(64),
    linkedin_url VARCHAR(512),
    confidence VARCHAR(32) NOT NULL DEFAULT 'GUESSED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_lead_contact_account ON lead_contact (lead_account_id);

-- ============================================================
-- Outreach Case (Phase 3 — Cold Outreach)
-- ============================================================
CREATE TABLE outreach_case (
    id UUID PRIMARY KEY,
    lead_account_id UUID NOT NULL REFERENCES lead_account(id),
    lead_contact_id UUID REFERENCES lead_contact(id),
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    initial_message TEXT,
    response_text TEXT,
    response_sentiment VARCHAR(32),
    qualification_signals JSONB DEFAULT '{}',
    first_contact_at TIMESTAMPTZ,
    last_response_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outreach_status ON outreach_case (status);

-- ============================================================
-- Qualified Opportunity (Phase 3 — Cold Outreach)
-- ============================================================
CREATE TABLE qualified_opportunity (
    id UUID PRIMARY KEY,
    outreach_case_id UUID REFERENCES outreach_case(id),
    lead_account_id UUID NOT NULL REFERENCES lead_account(id),
    lead_contact_id UUID REFERENCES lead_contact(id),
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    problem_statement TEXT,
    budget_indication VARCHAR(128),
    timeline_indication VARCHAR(128),
    requirements_summary TEXT,
    next_contact_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ============================================================
-- Project Offer
-- ============================================================
CREATE TABLE project_offer (
    id UUID PRIMARY KEY,
    qualified_opportunity_id UUID REFERENCES qualified_opportunity(id),
    lead_account_id UUID REFERENCES lead_account(id),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    origin VARCHAR(32) NOT NULL DEFAULT 'INBOUND',
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    client_contact_info TEXT,
    requirements JSONB DEFAULT '{}',
    deadline TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_offer_status ON project_offer (status);

-- ============================================================
-- Case (APPLICATION / PROPOSAL / SOLUTION_SALES)
-- ============================================================
CREATE TABLE app_case (
    id UUID PRIMARY KEY,
    project_offer_id UUID NOT NULL REFERENCES project_offer(id),
    provider_profile_id UUID REFERENCES provider_profile(id),
    case_type VARCHAR(32) NOT NULL DEFAULT 'APPLICATION',
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    match_score DOUBLE PRECISION,
    positioning_statement TEXT,
    metadata JSONB DEFAULT '{}',
    outcome VARCHAR(32),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    submitted_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ
);

CREATE INDEX idx_case_type_status ON app_case (case_type, status);
CREATE INDEX idx_case_offer ON app_case (project_offer_id);

-- ============================================================
-- Evidence Layer
-- ============================================================
CREATE TABLE evidence_item (
    id UUID PRIMARY KEY,
    provider_profile_id UUID NOT NULL REFERENCES provider_profile(id),
    evidence_type VARCHAR(32) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    related_skill_concept_ids TEXT[],
    confidence DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    source_refs JSONB DEFAULT '[]',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_evidence_profile ON evidence_item (provider_profile_id);

CREATE TABLE skill_evidence (
    id UUID PRIMARY KEY,
    provider_profile_id UUID NOT NULL REFERENCES provider_profile(id),
    skill_concept_id VARCHAR(128) NOT NULL,
    strength VARCHAR(32) NOT NULL,
    evidence_item_ids UUID[],
    recency VARCHAR(32) NOT NULL DEFAULT 'CURRENT',
    confidence DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(provider_profile_id, skill_concept_id)
);

CREATE INDEX idx_skill_evidence_profile ON skill_evidence (provider_profile_id);

-- ============================================================
-- Artifact Layer
-- ============================================================
CREATE TABLE source_document (
    id UUID PRIMARY KEY,
    owner_type VARCHAR(32) NOT NULL,
    owner_id UUID NOT NULL,
    source_type VARCHAR(32) NOT NULL,
    original_filename VARCHAR(512),
    content_type VARCHAR(128),
    raw_text TEXT,
    file_url VARCHAR(1024),
    content_hash VARCHAR(64) NOT NULL,
    extraction_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_source_doc_owner ON source_document (owner_type, owner_id);

CREATE TABLE structured_artifact (
    id UUID PRIMARY KEY,
    artifact_type VARCHAR(32) NOT NULL,
    owner_type VARCHAR(32) NOT NULL,
    owner_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    schema_version VARCHAR(16) NOT NULL DEFAULT '1.0',
    data JSONB NOT NULL DEFAULT '{}',
    evidence_refs JSONB DEFAULT '[]',
    source_document_ids UUID[],
    generated_by_ai_run_id UUID,
    version INTEGER NOT NULL DEFAULT 1,
    reviewed_by UUID,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_artifact_owner ON structured_artifact (owner_type, owner_id);
CREATE INDEX idx_artifact_type ON structured_artifact (artifact_type);

CREATE TABLE rendered_artifact (
    id UUID PRIMARY KEY,
    structured_artifact_id UUID NOT NULL REFERENCES structured_artifact(id),
    render_format VARCHAR(16) NOT NULL,
    renderer VARCHAR(64) NOT NULL,
    renderer_version VARCHAR(16),
    file_url VARCHAR(1024),
    content_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_render_artifact ON rendered_artifact (structured_artifact_id);

-- ============================================================
-- Matching
-- ============================================================
CREATE TABLE match_run (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES app_case(id),
    run_version VARCHAR(16) NOT NULL DEFAULT '1.0',
    prompt_key VARCHAR(128),
    model VARCHAR(64),
    total_candidates INTEGER,
    returned_results INTEGER,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE match_result (
    id UUID PRIMARY KEY,
    match_run_id UUID NOT NULL REFERENCES match_run(id),
    case_id UUID NOT NULL REFERENCES app_case(id),
    provider_profile_id UUID NOT NULL REFERENCES provider_profile(id),
    overall_score DOUBLE PRECISION NOT NULL,
    requirement_score DOUBLE PRECISION,
    experience_score DOUBLE PRECISION,
    capacity_score DOUBLE PRECISION,
    matching_points TEXT[],
    gaps TEXT[],
    highlights TEXT[],
    match_rationale TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_match_result_case ON match_result (case_id);
CREATE INDEX idx_match_result_profile ON match_result (provider_profile_id);

-- ============================================================
-- AI Run Tracking
-- ============================================================
CREATE TABLE ai_run (
    id UUID PRIMARY KEY,
    case_id UUID REFERENCES app_case(id),
    task_type VARCHAR(64) NOT NULL,
    prompt_key VARCHAR(128) NOT NULL,
    prompt_version VARCHAR(16) NOT NULL,
    model VARCHAR(64) NOT NULL,
    temperature VARCHAR(8),
    input_hash VARCHAR(64) NOT NULL,
    output_hash VARCHAR(64),
    output_schema_version VARCHAR(16),
    status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    error_message TEXT,
    retry_count INTEGER DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ai_run_case ON ai_run (case_id);

-- ============================================================
-- Review
-- ============================================================
CREATE TABLE review_entry (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES app_case(id),
    reviewer_id UUID NOT NULL,
    decision VARCHAR(32) NOT NULL,
    comment TEXT,
    changes JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_review_case ON review_entry (case_id);

-- ============================================================
-- Email Drafts
-- ============================================================
CREATE TABLE email_draft (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES app_case(id),
    type VARCHAR(32) NOT NULL,
    subject VARCHAR(512),
    body TEXT,
    recipient_email VARCHAR(255),
    recipient_name VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    scheduled_at TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_email_case ON email_draft (case_id);

-- ============================================================
-- Workflow Runs
-- ============================================================
CREATE TABLE workflow_run (
    id UUID PRIMARY KEY,
    case_id UUID NOT NULL REFERENCES app_case(id),
    workflow_key VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    current_step_id VARCHAR(64),
    context JSONB DEFAULT '{}',
    correlation_id VARCHAR(64),
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_workflow_case ON workflow_run (case_id);
CREATE INDEX idx_workflow_correlation ON workflow_run (correlation_id);
