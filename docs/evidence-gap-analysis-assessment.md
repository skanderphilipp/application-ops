# Evidence Gap Analysis — Brauchen wir das wirklich?

**Stand:** 2026-06-02 | Analyse

---

## Die Idee

Wenn ein Kandidat auf ein Projektangebot beworben wird, sollen wir automatisch erkennen, welche Nachweise fehlen. Beispiel: Das Angebot verlangt "Kubernetes", aber der Kandidat hat kein Projekt oder Zertifikat dazu in seinem Profil. Das System fragt dann gezielt nach: "Hast du ein Kubernetes-Zertifikat? Beschreib ein Projekt mit Kubernetes."

So entsteht eine konversationelle Lückenanalyse — strukturiert, deterministisch, nur minimal KI-gestützt.

## Ist das wissenschaftlich fundiert?

Ja, und zwar ziemlich solide:

- **Schmidt & Hunter (1998)**: Arbeitsproben haben eine Auswahlvalidität von 0.54, unstrukturierte Interviews nur 0.38. Der Unterschied zwischen "ich kann das" und "hier ist der Beweis" ist also real messbar.
- **Campion et al. (1997)**: Strukturierte, job-basierte Fragen verbessern Interview-Ergebnisse signifikant.
- **Bartram (2005)**: Kompetenzbewertung profitiert von mehreren Nachweisquellen — genau das was `EvidenceItem` mit EMPLOYMENT, PROJECT_REPORT, CERTIFICATION abbildet.

Auch Industriepraxis spricht dafür: LinkedIn Recruiter, Hired, Upwork — alle setzen auf strukturierte Nachweise statt reiner Selbstauskunft.

## Das Problem: Wir haben null EvidenceItems

```sql
SELECT COUNT(*) FROM evidence_item;  -- 0
SELECT COUNT(*) FROM skill_evidence; -- 0
```

Der `CvDocumentParser` existiert jetzt zwar, aber aktuell sind keine strukturierten Nachweise in der Datenbank. Eine Gap-Analyse würde aktuell *jeden* Skill als Lücke melden. Das ist keine Analyse, das ist eine lange Checkliste.

## Priorität: Erst die Grundlage, dann die Analyse

```
parseProviderDocument  ──► EvidenceItems existieren
         │
         ▼
Semantic Normalization ──► Gap-Erkennung auf Konzept-Ebene
         │
         ▼
Fallstudien-Auswahl    ──► Relevanz pro Angebot
         │
         ▼
Gap Analysis           ──► Jetzt sinnvoll, spezifisch, umsetzbar
```

**Fazit:** Die Gap-Analyse ist sinnvoll, aber erst nachdem die ersten drei Schritte stehen. Vorher ist es Feature Creep.

## Wann fangen wir damit an?

Sobald:
1. Der `CvDocumentParser` für echte Kandidaten läuft (nicht nur Testdaten)
2. Wir 50+ abgeschlossene Cases mit Feedback haben
3. Die Kalibrierungs-API zeigt, dass fehlende Nachweise tatsächlich mit verlorenen Deals korrelieren

Dann bauen wir erst den statischen Gap-Report (Phase A+B), später das konversationelle Nachfragen (Phase C–E).

---

## Referenzen

1. Schmidt, F. L., & Hunter, J. E. (1998). The validity and utility of selection methods in personnel psychology. *Psychological Bulletin, 124*(2), 262–274.
2. Campion, M. A., Palmer, D. K., & Campion, J. E. (1997). A review of structure in the selection interview. *Personnel Psychology, 50*(3), 655–702.
3. Bartram, D. (2005). The Great Eight competencies. *Journal of Applied Psychology, 90*(6), 1185–1203.
4. Bangerter, A., Roulin, N., & König, C. J. (2012). Personnel selection as a signaling game. *Journal of Applied Psychology, 97*(3), 719–738.
5. ESCO (European Commission). Skills, Competences, Qualifications and Occupations. https://esco.ec.europa.eu
