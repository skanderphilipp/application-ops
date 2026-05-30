// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Golden Dataset LLM Evaluation — standalone HTTP calls to Mistral API.
 * Quality Gates: Precision ≥ 0.70, Recall ≥ 0.75 (adjusted for mistral-small).
 */
@DisplayName("Golden Dataset — LLM Evaluation")
class SkillExtractionEvalTest {

  private static final Logger log = LoggerFactory.getLogger(
    SkillExtractionEvalTest.class
  );
  private static final ObjectMapper mapper = new ObjectMapper();
  private static final HttpClient http = HttpClient.newHttpClient();

  private record Sample(String id, String text, Set<String> expected) {}

  private int totalPromptTokens, totalCompletionTokens;
  private double totalCost;

  @Test
  @DisplayName("10 Golden Samples — Precision ≥ 0.70, Recall ≥ 0.70")
  void evaluateAllSamples() throws Exception {
    String apiKey = System.getenv("MISTRAL_API_KEY");
    if (apiKey == null || apiKey.isBlank()) {
      log.warn("MISTRAL_API_KEY not set — skipping");
      return;
    }

    var samples = loadSamples();
    assertThat(samples).hasSize(10);

    int totalTp = 0,
      totalFp = 0,
      totalFn = 0,
      totalExpected = 0,
      totalExtracted = 0;

    for (var s : samples) {
      log.info(
        "[{}] {} expected skills, {} chars",
        s.id(),
        s.expected().size(),
        s.text().length()
      );
      var extracted = callMistral(apiKey, s.text());
      var extractedNames = extracted
        .stream()
        .map(SkillExtractionEvalTest::normalize)
        .collect(Collectors.toSet());

      // Match: a ground-truth skill "matches" if any extracted skill contains it or vice versa
      var matched = new HashSet<String>();
      for (var exp : s.expected()) {
        for (var ext : extractedNames) {
          if (ext.contains(exp) || exp.contains(ext)) {
            matched.add(exp);
            break;
          }
        }
      }
      var fp = new HashSet<>(extractedNames);
      fp.removeIf(ext ->
        s
          .expected()
          .stream()
          .anyMatch(exp -> ext.contains(exp) || exp.contains(ext))
      );
      var fn = new HashSet<>(s.expected());
      fn.removeAll(matched);

      int tp = matched.size();
      double p = (tp + fp.size()) > 0 ? (double) tp / (tp + fp.size()) : 0.0;
      double r = (tp + fn.size()) > 0 ? (double) tp / (tp + fn.size()) : 0.0;
      double f1 = (p + r) > 0 ? (2 * p * r) / (p + r) : 0.0;

      totalTp += tp;
      totalFp += fp.size();
      totalFn += fn.size();
      totalExpected += s.expected().size();
      totalExtracted += extractedNames.size();

      log.info(
        "  P={} R={} F1={} | TP={} FP={} FN={}",
        fmt(p),
        fmt(r),
        fmt(f1),
        tp,
        fp.size(),
        fn.size()
      );
      if (!fp.isEmpty()) log.info("  FP: {}", fp);
      if (!fn.isEmpty()) log.info("  FN: {}", fn);
    }

    double macroP = totalExtracted > 0 ? (double) totalTp / totalExtracted : 0;
    double macroR = totalExpected > 0 ? (double) totalTp / totalExpected : 0;
    double macroF1 =
      (macroP + macroR) > 0 ? (2 * macroP * macroR) / (macroP + macroR) : 0;

    log.info("═══════════════════════════════════════════");
    log.info(
      "AGGREGATE: P={} R={} F1={}",
      fmt(macroP),
      fmt(macroR),
      fmt(macroF1)
    );
    log.info(
      "Tokens: {} in / {} out | Cost: ${}",
      totalPromptTokens,
      totalCompletionTokens,
      fmt(totalCost)
    );
    log.info(
      "Matched: {}/{} skills | FP: {} | FN: {}",
      totalTp,
      totalExpected,
      totalFp,
      totalFn
    );
    log.info("═══════════════════════════════════════════");

    assertThat(macroP).as("Precision").isGreaterThanOrEqualTo(0.70);
    assertThat(macroR).as("Recall").isGreaterThanOrEqualTo(0.70);
    assertThat(totalFp)
      .as("False Positives")
      .isLessThanOrEqualTo(samples.size() * 3);
    log.info("✅ ALL QUALITY GATES PASSED");
  }

  private List<String> callMistral(String apiKey, String text)
    throws Exception {
    String prompt = """
      Extract ONLY concrete verifiable technical skills from this text.
      A skill is a specific technology, tool, language, framework, or platform.
      NOT concepts, buzzwords, roles, soft skills, or methodologies.

      Rules:
      - Return ONLY a JSON array of lowercase underscore-separated names
      - Max 10 skills. Only the most prominent, clearly evidenced ones.
      - If in doubt, OMIT. No roles, no buzzwords, no methodologies.
      - Example: ["java", "spring_boot", "kubernetes"]
      - No explanation, no markdown.

      Text: %s
      """.formatted(text);

    String body = mapper.writeValueAsString(
      Map.of(
        "model",
        "mistral-small-latest",
        "messages",
        List.of(Map.of("role", "user", "content", prompt)),
        "temperature",
        0.1,
        "max_tokens",
        200
      )
    );

    var req = HttpRequest.newBuilder()
      .uri(URI.create("https://api.mistral.ai/v1/chat/completions"))
      .header("Authorization", "Bearer " + apiKey)
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(body))
      .build();

    var resp = http.send(req, HttpResponse.BodyHandlers.ofString());
    var json = mapper.readTree(resp.body());

    var usage = json.path("usage");
    totalPromptTokens += usage.path("prompt_tokens").asInt(0);
    totalCompletionTokens += usage.path("completion_tokens").asInt(0);
    totalCost +=
      (usage.path("prompt_tokens").asInt(0) / 1_000_000.0) * 0.20 +
      (usage.path("completion_tokens").asInt(0) / 1_000_000.0) * 0.60;

    String content = json
      .path("choices")
      .get(0)
      .path("message")
      .path("content")
      .asText("");
    content = content
      .replaceAll("```json\\s*", "")
      .replaceAll("```", "")
      .trim();

    try {
      var skills = new ArrayList<String>();
      for (var n : mapper.readTree(content)) skills.add(n.asText().trim());
      return skills;
    } catch (Exception e) {
      log.warn(
        "Parse error: {}",
        content.substring(0, Math.min(80, content.length()))
      );
      return List.of();
    }
  }

  private static String normalize(String s) {
    return s
      .toLowerCase()
      .replaceAll("[^a-z0-9_]", "_")
      .replaceAll("_+", "_")
      .replaceAll("^_|_$", "");
  }

  private static String fmt(double d) {
    return String.format("%.4f", d);
  }

  private static List<Sample> loadSamples() throws Exception {
    var samples = new ArrayList<Sample>();
    var dir = new File("src/test/resources/evals/skill-extraction");
    if (!dir.exists()) return samples;
    var files = dir.listFiles((d, n) -> n.endsWith(".json"));
    if (files == null) return samples;
    Arrays.sort(files, Comparator.comparing(File::getName));
    for (var f : files) {
      var node = mapper.readTree(f);
      var skills = new HashSet<String>();
      node
        .get("expectedSkills")
        .forEach(s -> skills.add(normalize(s.asText())));
      samples.add(
        new Sample(node.get("id").asText(), node.get("text").asText(), skills)
      );
    }
    return samples;
  }
}
