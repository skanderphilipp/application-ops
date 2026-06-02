# Produktions-Readiness — Stand & Offene Punkte

**Stand:** 2026-05-28 | Laufend aktualisiert

Kein formelles Audit — eher eine Checkliste, was wir für den Produktiveinsatz mit dem ersten CRM-Kunden brauchen und was noch fehlt.

---

## ✅ Erledigt

### Sicherheit & API-Qualität
- Secrets aus dem Code raus (Mistral Key, DB-Passwort, MinIO) — nur noch Environment Variables
- Actuator-Endpunkte auf health, metrics, prometheus reduziert
- RFC 7807 Problem Details für Fehler — keine Stack-Traces mehr in API-Responses
- Jakarta Validation DTOs mit `@Valid` auf allen Controller-Endpunkten
- Bucket4j Rate Limiting per `@RateLimit` Annotation (Ingestion: 5/min, Cases: 20/10min, Parse: 10/5min)
- Max Upload-Size: 10MB

### Daten & Matching
- Kritische DB-Indizes: `idx_case_provider`, `idx_match_result_run`, GIN auf `evidence_item_ids`
- Paginierung auf allen Listen-Endpunkten (`?page=0&size=20`)
- Chunked Provider-Scoring im MatchPipeline (PriorityQueue, 500er Chunks)
- `ivfflat.probes = 10` via HikariCP `connection-init-sql`
- `CvDocumentParser` — KI-gestützte Extraktion von Skills + Berufserfahrung aus PDF-Lebensläufen

### Deployment
- Multi-Stage Dockerfile (Eclipse Temurin 21, ZGC, non-root User, Healthcheck)
- Production Profile (`application-prod.yml`) mit HikariCP-Tuning
- Docker Compose App-Service unter `--profile full`

### Dokumentation
- README.md, CONTRIBUTING.md, LICENSE (AGPLv3)
- arc42 Architekturdokumentation
- 5 ADRs mit wissenschaftlichen Referenzen
- Roadmap

---

## ❌ Offen (sortiert nach Wichtigkeit)

### Bald (vor Produktiv-Golive)
- [ ] **O1–O2**: Custom Metrics (`@Timed` auf Matching, Case-Erstellung) + HealthIndicators für NATS, MinIO, Mistral
- [ ] **R1**: Circuit Breaker für Mistral-Aufrufe (`@Retry` + Fallback auf Ontologie-Mapping)
- [ ] **R2**: S3ObjectStorage graceful degrade statt Crash bei MinIO-Ausfall
- [ ] **D11**: `@Transactional` auf MatchPipeline

### Mittelfristig
- [ ] **T1–T3**: Integration-Tests für NATS-Roundtrips, MinIO-Uploads, voller Matching-Durchlauf
- [ ] **L2**: Kubernetes Manifests / Helm Chart
- [ ] **L3**: GitHub Actions CI (Build + Test)
- [ ] **S10**: CORS-Konfiguration
- [ ] **R4**: Docling Worker Docker-Image (aktuell nur lokal via Python venv)
- [ ] **R6**: NATS Durable Consumer + Dead Letter Queue

### Später / Nice-to-have
- [ ] **D9**: FK-Constraints für Array-Spalten (Denormalisierung akzeptiert für Performance)
- [ ] **D10**: CHECK-Constraints auf Enum-basierten VARCHAR-Spalten
- [ ] **D13**: `fullSweepCandidateLimit` dynamisch statt hart auf 200
- [ ] **O6**: Grafana Dashboards
- [ ] **T4**: k6-Lasttests

### Definitiv nicht vor Produktiv-Golive
- Partitioning (D8) — unter 1M Zeilen unnötig
- Backup-Strategie (B1–B3) — liegt beim Betreiber, nicht in der App
- Spring Security (S2) — System-zu-System, VLAN/VPN-basiert
- OWASP Dependency Check (S9) — separat im CI-Pipeline
