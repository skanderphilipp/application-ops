// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.AiClient;
import bentech.app.applicationops.core.ai.SkillExtractionService;
import bentech.app.applicationops.core.domain.SourceDocument;
import bentech.app.applicationops.core.repository.SourceDocumentRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

/**
 * Parses a docling-extracted SourceDocument (CV markdown) into structured
 * ProviderProfile + EvidenceItems via AI extraction.
 *
 * <p>Flow:
 * <ol>
 *   <li>Reads SourceDocument.rawText (already parsed by docling)</li>
 *   <li>Extracts skills via {@link SkillExtractionService}</li>
 *   <li>Extracts experience, education, contact via AI prompt</li>
 *   <li>Delegates to {@link CvParsingService} for persistence</li>
 *   <li>Marks SourceDocument as EXTRACTED</li>
 * </ol>
 *
 * <p>This is the missing link between docling PDF parsing and structured
 * evidence creation — the 🔴 Priority 1 task for production readiness.
 *
 */
@Service
@ConditionalOnBean({ AiClient.class, CvParsingService.class })
public class CvDocumentParser {

  private static final Logger log = LoggerFactory.getLogger(
    CvDocumentParser.class
  );
  private final SourceDocumentRepository sourceDocumentRepo;
  private final SkillExtractionService skillExtraction;
  private final CvParsingService cvParsingService;
  private final AiClient aiClient;
  private final ObjectMapper mapper = new ObjectMapper();

  private static final String EXTRACT_CV_SECTIONS_PROMPT = """
    Extrahiere die folgenden strukturierten Informationen aus dem Lebenslauf-Text.
    Antworte NUR als JSON-Objekt ohne Markdown-Formatierung.

    {
      "fullName": "Vorname Nachname",
      "contact": {
        "email": "email@example.com",
        "phone": "+49 ...",
        "location": "Stadt, Land"
      },
      "experience": [
        {
          "title": "Position/Jobtitel",
          "company": "Firmenname",
          "description": "Kurze Beschreibung der Tätigkeiten und Erfolge (1-2 Sätze)"
        }
      ],
      "education": [
        {
          "degree": "Abschluss (z.B. B.Sc. Wirtschaftsinformatik)",
          "institution": "Hochschule/Universität",
          "details": "Zeitraum, Schwerpunkte, Auszeichnungen"
        }
      ]
    }

    WICHTIG:
    - fullName MUSS aus dem Text extrahiert werden (meist die Überschrift).
    - experience: Jede relevante berufliche Station als eigener Eintrag.
      Maximal 5 Einträge, die relevantesten zuerst.
    - education: Jeder relevante Bildungsabschluss als eigener Eintrag.
    - Wenn ein Feld nicht im Text steht, leer lassen oder leeres Array verwenden.

    Text:
    %s
    """;

  public CvDocumentParser(
    SourceDocumentRepository sourceDocumentRepo,
    SkillExtractionService skillExtraction,
    CvParsingService cvParsingService,
    AiClient aiClient
  ) {
    this.sourceDocumentRepo = sourceDocumentRepo;
    this.skillExtraction = skillExtraction;
    this.cvParsingService = cvParsingService;
    this.aiClient = aiClient;
    log.info("CvDocumentParser ready — AI-powered CV document parsing active");
  }

  /**
   * Parses a SourceDocument (CV markdown from docling) into structured
   * ProviderProfile + EvidenceItems.
   *
   * @param providerProfileId the provider to update (or null to create new)
   * @param sourceDocumentId  the SourceDocument with docling-extracted markdown
   * @return parse result with profile ID, skills count, evidence count
   */
  public CvParsingService.CvParseResult parseProviderDocument(
    UUID providerProfileId,
    UUID sourceDocumentId
  ) {
    // 1. Load the source document
    SourceDocument doc = sourceDocumentRepo
      .findById(sourceDocumentId)
      .orElseThrow(() ->
        new IllegalArgumentException(
          "SourceDocument not found: " + sourceDocumentId
        )
      );

    String markdown = doc.getRawText();
    if (markdown == null || markdown.isBlank()) {
      throw new IllegalStateException(
        "SourceDocument has no extracted text: " + sourceDocumentId +
        ". Ensure docling has processed this document (extractionStatus=PARSED)."
      );
    }

    log.info(
      "Parsing CV document: docId={}, textLength={}",
      sourceDocumentId,
      markdown.length()
    );

    // 2. Extract skills via SkillExtractionService (AI-powered)
    var extractedSkills = skillExtraction.extract(markdown);
    String skillsJson = mapper.valueToTree(
      extractedSkills.stream()
        .map(SkillExtractionService.ExtractedSkill::name)
        .collect(Collectors.toList())
    ).toString();

    log.info("Extracted {} skills from CV", extractedSkills.size());

    // 3. Extract experience, education, contact via AI
    CvSections sections = extractCvSections(markdown);
    String experienceJson = mapper.valueToTree(sections.experience()).toString();
    String educationJson = mapper.valueToTree(sections.education()).toString();
    String contactJson = mapper.valueToTree(sections.contact()).toString();

    log.info(
      "Extracted CV sections: experience={}, education={}, hasContact={}",
      sections.experience().size(),
      sections.education().size(),
      !sections.contact().isEmpty()
    );

    // 4. Delegate to CvParsingService for persistence
    CvParsingService.CvParseResult result = cvParsingService.parse(
      sections.fullName(),
      markdown,
      skillsJson,
      contactJson,
      experienceJson,
      educationJson
    );

    // 5. Mark source document as extracted
    doc.setExtractionStatus("EXTRACTED");
    sourceDocumentRepo.save(doc);

    log.info(
      "CV document parsed: profileId={}, skills={}, evidence={}",
      result.profileId(),
      result.skillsCount(),
      result.evidenceCreated()
    );
    return result;
  }

  // ─── AI Extraction ─────────────────────────────────────

  @SuppressWarnings("unchecked")
  private CvSections extractCvSections(String markdown) {
    String prompt = EXTRACT_CV_SECTIONS_PROMPT.formatted(markdown);
    String response = aiClient.complete("extract_cv_sections_v1", prompt);

    try {
      JsonNode root = mapper.readTree(cleanJson(response));

      String fullName = root.path("fullName").asText("Unknown");

      Map<String, String> contact = new LinkedHashMap<>();
      JsonNode contactNode = root.path("contact");
      if (!contactNode.isMissingNode() && contactNode.isObject()) {
        contactNode.fields().forEachRemaining(f ->
          contact.put(f.getKey(), f.getValue().asText())
        );
      }

      List<Map<String, String>> experience = new ArrayList<>();
      JsonNode expNode = root.path("experience");
      if (expNode.isArray()) {
        for (JsonNode e : expNode) {
          Map<String, String> entry = new LinkedHashMap<>();
          e.fields().forEachRemaining(f ->
            entry.put(f.getKey(), f.getValue().asText())
          );
          experience.add(entry);
        }
      }

      List<Map<String, String>> education = new ArrayList<>();
      JsonNode eduNode = root.path("education");
      if (eduNode.isArray()) {
        for (JsonNode e : eduNode) {
          Map<String, String> entry = new LinkedHashMap<>();
          e.fields().forEachRemaining(f ->
            entry.put(f.getKey(), f.getValue().asText())
          );
          education.add(entry);
        }
      }

      return new CvSections(fullName, contact, experience, education);
    } catch (JsonProcessingException e) {
      log.error("Failed to parse CV sections AI response", e);
      return new CvSections("Unknown", Map.of(), List.of(), List.of());
    }
  }

  private String cleanJson(String response) {
    return response
      .replaceAll("```json\\s*", "")
      .replaceAll("```\\s*", "")
      .trim();
  }

  private record CvSections(
    String fullName,
    Map<String, String> contact,
    List<Map<String, String>> experience,
    List<Map<String, String>> education
  ) {}
}
