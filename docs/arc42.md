# arc42 Architekturdokumentation — ApplicationOps Engine

**Version:** 1.0  
**Stand:** 2026-06-03  
**Autor:** Skander Ben Abdelmalak (bentech.app)

> Diese Dokumentation folgt dem arc42-Template (v8.0) — dem Standard für Softwarearchitektur-Dokumentation im deutschsprachigen Raum.

---

## 1. Einführung und Ziele

### 1.1 Aufgabenstellung

ApplicationOps ist eine **headless Supply-Demand-Matching-Plattform** für IT-Dienstleister und Personalvermittler. Sie automatisiert den Matching-Prozess zwischen Projektanfragen (Offers) und Dienstleister-Profilen (Provider Profiles) durch eine mehrstufige Pipeline:

1. **pgvector-Cosinus-Ähnlichkeit** — erste Kandidatenauswahl
2. **LLM-Skill-Normalisierung** — semantisches Verständnis von Skill-Beziehungen
3. **Gewichtetes Scoring** — 60% Skill-Overlap + 25% Erfahrung + 15% Kapazität

### 1.2 Qualitätsziele

| Nr. | Ziel | Messgröße |
|-----|------|-----------|
| Q1 | Korrekte Matches | Precision@10 > 0.80 (gemessen via Feedback-Loop) |
| Q2 | Matching-Geschwindigkeit | < 5 Sekunden für 100 Provider |
| Q3 | Nachvollziehbarkeit | Jeder Match hat `matchingPoints`, `gaps` und `rationale` |
| Q4 | API-Stabilität | Keine Breaking Changes ohne Major-Version |
| Q5 | Kosteneffizienz | LLM-Kosten < $0.01 pro Match |

### 1.3 Stakeholder

| Rolle | Erwartung |
|-------|-----------|
| **Vermittler/Recruiter** | Schnelle, qualitativ hochwertige Matches |
| **Dienstleister/Freelancer** | Faire Bewertung, Nachweis ihrer Skills |
| **CRM-Integratoren** | Stabile REST API, paginierte Listen |
| **KI-Agenten** (Claude, Copilot) | MCP-Tools für autonomes Matching |
| **Entwickler (Open Source)** | Saubere DDD-Architektur, dokumentierte ADRs |

---

## 2. Randbedingungen

| Kategorie | Randbedingung |
|-----------|--------------|
| **Technisch** | Java 21, Spring Boot 4.0.6, PostgreSQL 17 + pgvector, NATS JetStream |
| **Organisatorisch** | Single-Developer-Projekt, Open Source (AGPLv3) |
| **Lizenz** | AGPLv3 mit Dual-Licensing-Option für Enterprise |
| **Betrieb** | Docker Compose für Entwicklung, Kubernetes für Produktion (geplant) |
| **Kosten** | LLM-Kosten müssen pro Match kalkulierbar sein (Mistral small ~$0.20/M Token) |
| **Compliance** | DSGVO-konform (EU-Hosting, keine Personen-Daten in LLM-Prompts ohne Opt-in) |

---

## 3. Kontextabgrenzung

```mermaid
C4Context
    title System Context — ApplicationOps Engine
    
    Person(recruiter, "Vermittler / Recruiter", "Nutzt das System via CRM")
    Person(candidate, "Dienstleister / Kandidat", "Stellt CV und Nachweise bereit")
    
    System(appops, "ApplicationOps Engine", "Semantisches Matching + Case-Lifecycle")
    
    System_Ext(crm, "CRM-System", "Externes CRM (z.B. Twenty, HubSpot, Salesforce)")
    System_Ext(mistral, "Mistral AI", "LLM für Skill-Extraktion und Normalisierung")
    System_Ext(minio, "MinIO / S3", "Object Storage für CVs und Artifacts")
    SystemDb(postgres, "PostgreSQL 17 + pgvector", "Relationale Daten + Vektor-Embeddings")
    
    Rel(recruiter, crm, "Arbeitet mit")
    Rel(crm, appops, "REST API", "HTTP/JSON")
    Rel(candidate, appops, "CV-Upload", "Multipart/PDF")
    Rel(appops, mistral, "Chat Completions API", "Spring AI")
    Rel(appops, postgres, "Speichert", "JDBC")
    Rel(appops, minio, "Speichert CVs & Artifacts", "S3 API")
```

### Externe Schnittstellen

| Schnittstelle | Protokoll | Richtung |
|--------------|-----------|----------|
| CRM → ApplicationOps | REST/JSON | Eingehend |
| ApplicationOps → Mistral AI | HTTPS (OpenAI-kompatibel) | Ausgehend |
| ApplicationOps → MinIO/S3 | S3 API | Ausgehend |
| ApplicationOps → NATS | TCP (NATS Protocol) | Beide |
| Docling Worker → NATS | TCP (NATS Protocol) | Beide |

---

## 4. Lösungsstrategie

### Grundprinzipien

1. **Domain-Driven Design**: Klare Trennung API → Core → Integration (Evans, 2003)
2. **Evidence-Based**: Jede Architekturentscheidung mit Paper-Referenz (Schmidt & Hunter, Bhola et al., etc.)
3. **AI suggests, deterministic gates decide**: LLM schlägt Skills vor, `SkillNormalizationService` cached und validiert
4. **Graceful Degradation**: Jede externe Abhängigkeit hat einen Fallback (LLM → Ontologie, NATS → Log, MinIO → local)

### Technologie-Stack

| Schicht | Technologie | Warum |
|---------|------------|-------|
| **Runtime** | Java 21 | LTS, Virtual Threads, ZGC |
| **Framework** | Spring Boot 4.0.6 | Enterprise-Standard, Spring AI-Integration |
| **AI** | Spring AI + Mistral (small + embed) | Provider-agnostisch via `ChatModel`-Abstraktion |
| **Datenbank** | PostgreSQL 17 + pgvector | Single DB für relational + vector (ADR-002) |
| **Messaging** | NATS JetStream | Leichtgewichtig, kein ZooKeeper (ADR-005) |
| **Storage** | MinIO (S3-kompatibel) | Self-hosted, keine Vendor-Lock-in |
| **PDF/OCR** | Docling + RapidOCR | Open Source, CPU-only |
| **PDF-Rendering** | Typst | Modernes LaTeX-Alternative, schneller |

---

## 5. Bausteinsicht

```mermaid
graph TD
    subgraph "API-Schicht (application-ops-api)"
        REST["REST Controller"]
        MCP["MCP Tools"]
        DTO["DTOs + Validation"]
        ERR["RFC 7807 Error Handling"]
        RL["Bucket4j Rate Limiting"]
    end
    
    subgraph "Domain-Schicht (application-ops-core)"
        MATCH["MatchingService + Pipeline"]
        CASE["CaseService<br/>(State Machine)"]
        EVD["EvidenceService<br/>+ CvDocumentParser"]
        ART["ArtifactDraftingService"]
        FB["FeedbackService"]
    end
    
    subgraph "AI-Schicht"
        AI["SpringAiClient<br/>(ChatModel)"]
        SKILL["SkillExtractionService"]
        NORM["SkillNormalizationService"]
        EMB["EmbeddingService"]
    end
    
    subgraph "Integration-Schicht"
        NATS["NatsEventBus<br/>+ Subscribers"]
        S3["S3ObjectStorage"]
        EVT["Spring Events"]
    end
    
    REST --> MATCH
    REST --> CASE
    REST --> EVD
    MCP --> MATCH
    MCP --> CASE
    MCP --> EVD
    
    MATCH --> AI
    MATCH --> EMB
    CASE --> EVT
    EVD --> AI
    EVD --> S3
    ART --> AI
    
    EVT --> NATS
```

### Black-Box: MatchingService

```mermaid
sequenceDiagram
    actor C as Client (CRM / Agent)
    participant API as REST API
    participant MS as MatchingService
    participant Pipe as MatchPipeline
    participant PG as PostgreSQL+pgvector
    participant AI as Mistral AI
    
    C->>API: POST /offers/{id}/match
    API->>MS: matchOffer(id, summary, skills)
    MS->>PG: Embedding erzeugen (mistral-embed)
    PG-->>MS: float[1536]
    MS->>Pipe: execute(run, offer, skills)
    
    Pipe->>PG: SELECT ... ORDER BY embedding <=> query LIMIT N
    PG-->>Pipe: Top-N Kandidaten
    
    Pipe->>AI: Skill-Normalisierung (LLM)
    AI-->>Pipe: Normalisierte Skill-Sets
    
    loop Chunked Scoring (500 pro Chunk)
        Pipe->>Pipe: WeightedOverlapStrategy.calculate()
    end
    
    Pipe-->>MS: MatchRun mit MatchResults
    MS-->>API: {status, candidates, results}
```

---

## 6. Laufzeitsicht

### Case-Lifecycle

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> MATCHING: startMatching()
    MATCHING --> POSITIONING: assignProvider()
    POSITIONING --> DOCUMENTING: startDocumentGeneration()
    DOCUMENTING --> REVIEW: submitForReview()
    REVIEW --> APPROVED: approve()
    REVIEW --> DOCUMENTING: requestChanges()
    APPROVED --> SUBMITTED: submit()
    SUBMITTED --> WON: markWon()
    SUBMITTED --> LOST: markLost()
    WON --> [*]
    LOST --> [*]
    NEW --> WITHDRAWN: withdraw()
    MATCHING --> WITHDRAWN: withdraw()
```

### Dokumenten-Pipeline

```mermaid
sequenceDiagram
    actor U as Nutzer
    participant API as REST API
    participant S3 as MinIO
    participant NATS as NATS JetStream
    participant DW as Docling Worker
    participant DB as PostgreSQL
    participant AI as Mistral AI
    
    U->>API: POST /source-documents/upload (PDF)
    API->>S3: putObject(bucket, key, bytes)
    S3-->>API: storagePath
    API->>DB: INSERT source_document (PENDING)
    API->>NATS: publish document.parse {documentId, minioObject}
    
    NATS-->>DW: pull_subscribe document.parse
    DW->>S3: getObject(bucket, key)
    S3-->>DW: PDF bytes
    DW->>DW: Docling OCR → Markdown
    DW->>NATS: publish document.parsed {documentId, markdown}
    
    NATS-->>API: subscribe document.parsed
    API->>DB: UPDATE source_document (PARSED, rawText=markdown)
    
    U->>API: POST /providers/{id}/parse-document/{docId}
    API->>AI: Skill-Extraktion (LLM)
    API->>AI: CV-Sektionen (Erfahrung, Bildung, Kontakt)
    API->>DB: INSERT ProviderProfile + EvidenceItems
```

---

## 7. Verteilungssicht

### Entwicklungsumgebung

```
┌──────────────────────────────────────────────┐
│              docker compose up -d             │
│                                              │
│  postgres:5438   nats:4222   redis:6389     │
│  minio:9000                                  │
│                                              │
│  + mvn spring-boot:run (:8081)              │
│  + python docling-worker/main.py            │
└──────────────────────────────────────────────┘
```

### Produktionsumgebung (geplant)

```
┌──────────────────────────────────────────────┐
│        docker compose --profile full         │
│                                              │
│  postgres   nats   redis   minio            │
│  app (Docker, 1GB limit, ZGC)  :8081       │
│  typst-worker (Docker)                      │
│  docling-worker (Docker)                    │
│                                              │
│  → Grafana Alloy (OTel Collector)           │
│  → Tempo (Traces) + Loki (Logs)             │
└──────────────────────────────────────────────┘
```

---

## 8. Querschnittskonzepte

| Konzept | Implementierung |
|---------|----------------|
| **Fehlerbehandlung** | RFC 7807 Problem Details via `GlobalExceptionHandler` |
| **Validierung** | Jakarta Validation auf DTOs + `@Valid` in Controllern |
| **Rate Limiting** | Bucket4j via `@RateLimit` Annotation + Interceptor |
| **Paginierung** | Spring Data `Pageable` + `Page<T>` auf allen Listen-Endpunkten |
| **Observability** | OpenTelemetry (Traces) + JSON-Logging (Logstash Encoder) |
| **DDD-Enforcement** | ArchUnit-Tests: API → Core (nie umgekehrt) |
| **Graceful Degradation** | `@ConditionalOnBean` + `@Autowired(required = false)` für alle externen Abhängigkeiten |
| **Secrets** | Environment Variables — keine Hardcoded Keys im Repository |

---

## 9. Architekturentscheidungen

Siehe [ADR-Verzeichnis](adr/):

| ADR | Entscheidung |
|-----|-------------|
| [001](adr/001-llm-skill-extraction.md) | LLM-basierte Skill-Extraktion statt regelbasiert |
| [002](adr/002-pgvector-embedding.md) | pgvector statt separater Vector-DB |
| [003](adr/003-headless-mcp.md) | Headless-Architektur mit MCP-Protokoll |
| [004](adr/004-evidence-backed.md) | Evidence-Backed Profiles |
| [005](adr/005-nats-jetstream.md) | NATS JetStream als Event Bus |

---

## 10. Qualitätsanforderungen

| Anforderung | Umsetzung |
|------------|-----------|
| **Korrektheit** | Matching-Pipeline mit deterministischen Gates, LLM nur für Vorschläge |
| **Nachvollziehbarkeit** | `MatchResult` enthält `matchingPoints`, `gaps`, `highlights`, `matchRationale` |
| **Robustheit** | Graceful Degradation für alle externen Dienste |
| **Wartbarkeit** | DDD-Schichttrennung, ADRs, 31 Testklassen |
| **Datenschutz** | Keine Personen-Daten in LLM-Prompts (nur Skills, keine Namen) |

---

## 11. Risiken und technische Schulden

| Risiko | Maßnahme | Priorität |
|--------|----------|-----------|
| LLM-Kosten eskalieren | Caching in `skill_concept`, Cost-Tracking in `AiRun` | 🟡 |
| `ivfflat` Approximationsfehler | `probes=10`, LLM-Normalisierung kompensiert | 🟢 |
| NATS Message-Loss | `LoggingEventBus` als Fallback, kein DLQ (TODO) | 🟡 |
| Kein Authentication-Framework | System-zu-System, VLAN/VPN-basiert — ausreichend für Phase 1 | 🟢 |
| MatchPipeline: O(n) Provider-Scoring | Chunked Processing mit PriorityQueue | 🟢 |

---

## 12. Glossar

| Begriff | Definition |
|---------|-----------|
| **Offer** | Projektanfrage eines Kunden (z.B. "Senior Java Developer gesucht") |
| **Provider Profile** | Profil eines Dienstleisters (Freelancer oder Firma) |
| **Case** | Konkrete Bewerbung eines Providers auf ein Offer |
| **Matching** | Bewertung, wie gut ein Provider zu einem Offer passt (Score 0.0–1.0) |
| **Evidence Item** | Belegbarer Nachweis einer Skill-Behauptung (Zertifikat, Projektbericht) |
| **Skill Concept** | Normalisierter Skill-Begriff mit Aliases und Transferability |
| **Docling** | Open-Source OCR/PDF-Parser (IBM Research) |
| **MCP** | Model Context Protocol — Standard für KI-Agenten-Tool-Integration |
| **ADR** | Architecture Decision Record — Dokumentierte Architekturentscheidung |
