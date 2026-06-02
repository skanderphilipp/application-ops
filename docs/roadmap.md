# Roadmap

## Phase 1 — Produktionsrelease 

- [x] Semantisches Matching (pgvector + LLM-Normalisierung)
- [x] Case-Lifecycle (NEW → WON/LOST)
- [x] Evidence-Backed Profiles (`CvDocumentParser`)
- [x] PDF-Pipeline (Docling + MinIO + NATS)
- [x] MCP-Tools für KI-Agenten
- [x] REST API mit Paginierung, Rate Limiting, RFC 7807 Errors
- [x] Docker Multi-Stage Image (ZGC, non-root)
- [x] CRM-Integration (REST API, Paginierung, Webhook)

## Phase 2 — Matching-Qualität 

- [ ] **Kalibrierungs-API**: Korrelationsanalyse zwischen Match-Score und Win-Rate
- [ ] **Semantic Normalization 2.0**: Transferability-Scoring zwischen Cloud-Plattformen
- [ ] **Feedback-Loop**: Automatische Gewichtsanpassung aus Lost-Deal-Analyse
- [ ] **A/B-Testing**: Parallele Scoring-Strategien vergleichen

## Phase 3 — Automatisierung 

- [ ] **Angebotsspezifische Fallstudien**: EvidenceItems automatisch für Offer zuschneiden
- [ ] **Typst Worker**: Automatische PDF-Erzeugung für Bewerbungsunterlagen
- [ ] **Gap-Analyse**: Fehlende Nachweise erkennen und Kandidaten zur Nachreichung auffordern
- [ ] **Docling Worker Docker**: Containerisiertes Deployment

## Phase 4 — Scale 

- [ ] **Kubernetes Deployment**: Helm Chart + Horizontal Pod Autoscaling
- [ ] **Multi-Tenant-Isolation**: Mandantentrennung auf Schema-Ebene
- [ ] **Partitioning**: Zeitbasierte Partitionierung für `match_result` und `ai_run`
- [ ] **Prometheus Alerting**: SLO-basierte Alerts für Matching-Latenz und Fehlerrate
