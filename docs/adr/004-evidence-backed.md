# ADR-004: Evidence-Backed Profiles statt reiner Selbstauskunft

**Status:** akzeptiert  
**Datum:** 2026-06-02  
**Entscheider:** Skander Ben Abdelmalak

## Kontext

Provider geben in ihren Profilen Skills an. Diese Selbstauskunft ist ungeprüft. Für Bewerbungen brauchen wir belegbare Nachweise.

## Entscheidung

Jede Skill-Behauptung muss durch ein `EvidenceItem` belegt werden können. Die Engine unterscheidet zwischen:

- **Behauptung** (`SkillEvidence`): "Kann Kubernetes"
- **Nachweis** (`EvidenceItem`): Projektbericht, Zertifikat, Arbeitszeugnis

Die Pipeline `SourceDocument → Docling → CvDocumentParser → EvidenceItem` automatisiert die Extraktion strukturierter Nachweise aus PDF-Lebensläufen.

## Begründung

- **Schmidt & Hunter (1998)**: Strukturierte Nachweise (Arbeitsproben) haben Validität **0.54** vs. unstrukturierte Interviews **0.38** — Differenz: **+0.16**
- **ESCO (European Commission)**: "Belegbarkeit ist Kernanforderung an Skill-Taxonomien"
- **Bangerter et al. (2012)**: Personnel Selection as a Signaling Game — Nachweise reduzieren asymmetrische Information zwischen Kandidat und Auftraggeber

## Konsequenzen

- `EvidenceItem` mit `EvidenceType` (EMPLOYMENT, PROJECT_REPORT, CERTIFICATION, EDUCATION)
- `SkillEvidence` verlinkt Skills mit `EvidenceItem`-UUIDs via PostgreSQL `uuid[]`
- Docling-Pipeline: PDF-Upload → MinIO → NATS → Docling Worker → `CvDocumentParser` → `EvidenceItem` + `ProviderProfile`
- Feedback-Loop: `overclaimedSkills` in `FeedbackItem` erfasst falsch behauptete Skills
