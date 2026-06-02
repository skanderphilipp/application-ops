# ADR-002: pgvector für Vektor-Ähnlichkeitssuche

**Status:** akzeptiert  
**Datum:** 2026-05-16  
**Entscheider:** Skander Ben Abdelmalak

## Kontext

Für das Matching müssen wir semantisch ähnliche Provider zu einer Projektanfrage finden. Optionen:

1. **Separate Vector-DB** (Pinecone, Weaviate, Milvus) — eigene Infrastruktur
2. **pgvector** — PostgreSQL-Erweiterung, selbe DB-Instanz

## Entscheidung

Wir verwenden **pgvector** mit `ivfflat`-Index und `vector_cosine_ops`.

## Begründung

- **Single Database Principle**: Eine DB-Instanz statt zwei reduziert operative Komplexität (Breck et al. 2017, ML Test Score Rule #18: "Minimize dependencies")
- **PostgreSQL 17**: Native `ivfflat`-Performance für bis zu 100K Vektoren ausreichend (sqrt(n) lists)
- **Embedding**: Mistral Embed (`mistral-embed`, 1536 Dimensionen) via Spring AI — provider-agnostisch

## Konsequenzen

- Keine zusätzliche Infrastruktur (kein Pinecone/Weaviate-Cluster)
- `ivfflat.probes = 10` via HikariCP `connection-init-sql` für bessere Recall-Rate
- `lists = 100` hartcodiert — muss bei >100K Providern auf `sqrt(n)` angepasst werden
- Approximativer Index: Einige False Negatives möglich, durch LLM-Normalisierung kompensiert
