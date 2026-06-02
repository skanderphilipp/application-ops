# ADR-003: Headless-Architektur mit MCP-Protokoll

**Status:** akzeptiert  
**Datum:** 2026-05-20  
**Entscheider:** Skander Ben Abdelmalak

## Kontext

Die Engine soll von KI-Agenten (Claude, Copilot, Zed Agent) und CRM-Systemen gleichermaßen nutzbar sein. Optionen:

1. **Nur REST API** — Standard, aber jeder Client braucht eigene Integration
2. **MCP-Protokoll** — Open Standard von Anthropic (2024), native KI-Agenten-Integration

## Entscheidung

**Beides**: REST API für CRM-Integration + MCP-Tools für KI-Agenten.

Die MCP-Tools (`ApplicationOpsMcpTools`) sind eine dünne Präsentationsschicht, die direkt an die Domain-Services delegiert. Keine Business-Logik in der MCP-Schicht.

## Begründung

- **Newman (2019)**: "Events as integration pattern" — MCP-Tools sind Events zwischen Agent und Domain
- **Evans (2003)**: Core Domain von Presentation entkoppeln — MCP ist eine von mehreren Präsentationsschichten
- **Herstellerunabhängigkeit**: MCP ist ein offener Standard, keine proprietäre API

## Konsequenzen

- Duale API: REST (`/api/v1/*`) + MCP (Spring AI MCP Server)
- MCP-Tools haben 1:1-Äquivalente zu REST-Endpunkten
- ArchUnit-Tests erzwingen DDD-Schichttrennung (API → Core, nie umgekehrt)
