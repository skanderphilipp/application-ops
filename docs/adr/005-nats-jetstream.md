# ADR-005: NATS JetStream als Event Bus

**Status:** akzeptiert  
**Datum:** 2026-05-22  
**Entscheider:** Skander Ben Abdelmalak

## Kontext

Die Engine braucht asynchrone Kommunikation zwischen Services: PDF-Upload → Docling-Parsing → Ergebnis-Speicherung. Optionen:

1. **Apache Kafka** — Industriestandard, aber hohe operative Komplexität (ZooKeeper)
2. **RabbitMQ** — Bewährt, aber kein natives Streaming
3. **NATS JetStream** — Leichtgewichtig, kein ZooKeeper, persistent

## Entscheidung

**NATS JetStream** als Event Bus für alle asynchronen Workflows.

Streams: `DOCUMENTS` (document.parse → document.parsed), `ARTIFACTS` (artifact.render → artifact.rendered), `CASES` (case.status.changed, case.completed).

## Begründung

- **"Choose boring technology"** (McKinney, 2015): NATS ist ein einzelnes Binary, kein Cluster-Overhead
- **Graceful degradation**: `NatsEventBus` → no-op wenn NATS nicht erreichbar, `LoggingEventBus` als Fallback
- **Pull-based consumer**: Docling Worker subscribed via JetStream pull — kein Message-Loss bei Worker-Neustart

## Konsequenzen

- Keine externe Abhängigkeit für Cluster-Koordination (kein ZooKeeper/etcd)
- Event-Schema: JSON-Payloads mit `documentId`, `minioObject`, `markdown` etc.
- Subscriber sind `@ConditionalOnProperty("nats.enabled")` — deaktivierbar für Dev/Test
- Kein Dead-Letter-Queue (DLQ) implementiert — fehlgeschlagene Messages werden verworfen (TODO)
