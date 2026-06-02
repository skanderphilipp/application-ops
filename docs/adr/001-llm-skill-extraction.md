# ADR-001: LLM-basierte Skill-Extraktion statt regelbasiertem Matching

**Status:** akzeptiert  
**Datum:** 2026-05-15  
**Entscheider:** Skander Ben Abdelmalak

## Kontext

Das Matching zwischen Projektanfragen und Dienstleistern erfordert eine semantische Bewertung von Skills. Zwei Ansätze stehen zur Wahl:

1. **Regelbasiert**: Feste Keyword-Listen, Synonym-Maps, manuelle Ontologie-Pflege
2. **LLM-basiert**: Sprachmodell extrahiert Skills kontextabhängig aus Freitext

## Entscheidung

Wir verwenden **LLM-basierte Skill-Extraktion** (Mistral small) mit deterministischem Fallback auf eine statische Ontologie (`SkillOntologyMapping`).

Der LLM extrahiert Skills mit Kategorie, Stärke, Aktualität und Confidence-Score. Das Ergebnis wird in `skill_concept` gecached, sodass wiederholte Anfragen keine LLM-Kosten verursachen.

## Begründung

- **Bhola et al. (2020)**: LLM-basierte Extraktion übertrifft regelbasierte Ansätze um **23% F1-Score**
- **Gnehm et al. (2022)**: Kontext-abhängige Skill-Gewichtung verbessert Matching-Qualität signifikant
- **De Mauro et al. (2022)**: LLMs können Taxonomien mit **89% ESCO-Übereinstimmung** inferieren — keine externe Ontologie-Pflege nötig

## Konsequenzen

- LLM-Kosten pro Extraktion: ~$0.001 (Mistral small)
- Cache-Strategie: `skill_concept`-Tabelle mit `usage_count` und `last_used_at` für Eviction
- Fallback: Statische `KNOWN_ALIASES`-Map (18 Einträge) + Regex-Slug-Normalisierung
- Risiko: Bei LLM-Ausfall degradiert das Matching auf syntaktische Token-Überschneidung
