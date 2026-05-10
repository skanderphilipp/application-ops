-- ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
-- Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

-- ============================================================
-- V2__prompt_templates.sql
-- Prompt-Versionierung: Templates in DB statt hardgecodet
-- ============================================================

CREATE TABLE prompt_template (
    id UUID PRIMARY KEY,
    prompt_key VARCHAR(128) NOT NULL,
    version VARCHAR(16) NOT NULL DEFAULT 'v1',
    template_text TEXT NOT NULL,
    model VARCHAR(64),
    temperature DOUBLE PRECISION DEFAULT 0.3,
    description VARCHAR(512),
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(prompt_key, version)
);

CREATE INDEX idx_prompt_key_active ON prompt_template (prompt_key, active);

-- Seed initial prompts from PromptRegistry
INSERT INTO prompt_template (id, prompt_key, version, template_text, model, description, active) VALUES
(gen_random_uuid(), 'extract_requirements_v1', 'v1',
 'Extrahiere strukturierte Projektanforderungen aus dem folgenden Text.
Antworte NUR als JSON ohne Markdown-Formatierung.

{
  "title": "string",
  "requiredSkills": ["string"],
  "seniority": "JUNIOR|MID|SENIOR|LEAD|PRINCIPAL",
  "industry": "string",
  "contractType": "freelance|permanent|either",
  "remoteShare": "remote|hybrid|onsite",
  "startDate": "YYYY-MM-DD",
  "duration": "string",
  "budgetIndication": "string",
  "keyResponsibilities": ["string"]
}

Text:
%s',
 'mistral-small-latest', 'Extract structured requirements from free text', true),

(gen_random_uuid(), 'extract_skills_v1', 'v1',
 'Extrahiere Skills aus dem folgenden Text. Ein Skill ist eine konkrete,
belegbare Fähigkeit oder Kompetenz — kein Buzzword.

Für jeden Skill bestimme:
- name: normalisierter Skill-Name (z. B. "spring_boot", nicht "Spring Boot Framework")
- category: TECHNICAL | DOMAIN | SOFT | TOOL | LANGUAGE | CERTIFICATION
- strength: PRIMARY | STRONG | WORKING_KNOWLEDGE | ADJACENT
- recency: CURRENT | RECENT | HISTORICAL
- confidence: 0.0-1.0
- evidence: konkreter Beleg aus dem Text (Zitat)

WICHTIG:
- Keine Skills erfinden die nicht im Text stehen.
- Confidence < 0.5 wenn der Skill nur implizit erwähnt wird.

Antworte NUR als JSON-Array:
[{"name":"skill_slug","category":"TECHNICAL","strength":"PRIMARY","recency":"CURRENT","confidence":0.9,"evidence":"Zitat"}]

Text:
%s',
 'mistral-small-latest', 'Extract skills with confidence from CV text', true),

(gen_random_uuid(), 'generate_positioning_v1', 'v1',
 'Erstelle eine Positionierung für einen Provider basierend auf den
Projektanforderungen und dem Provider-Profil.

Projekt: %s
Provider: %s (Typ: %s)
Skills: %s
Erfahrung: %d Jahre
Match-Score: %.0f%%

Die Positionierung soll erklären, warum dieser Provider besonders
gut zum Projekt passt. Maximal 3 Absätze.

Antworte NUR mit dem Positionierungstext, kein JSON.',
 'mistral-small-latest', 'Generate positioning statement for provider-project match', true),

(gen_random_uuid(), 'classify_feedback_v1', 'v1',
 'Analysiere das folgende Feedback zu einem verlorenen Projekt.
Extrahiere strukturierte Informationen.

Feedback:
%s

Antworte NUR als JSON:
{
  "primaryReason": "missing_skill_depth|budget|timing|competitor|other",
  "missingSkills": ["string"],
  "overclaimedSkills": ["string"],
  "sentiment": "positive|neutral|negative",
  "actionableInsight": "string"
}',
 'mistral-small-latest', 'Classify lost-deal feedback into structured categories', true);
