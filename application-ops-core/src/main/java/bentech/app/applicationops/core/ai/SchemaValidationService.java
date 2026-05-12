// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Validiert StructuredArtifact-Daten gegen JSON-Schemas (Draft-07 subset).
 *
 * Dependency-freie Implementierung — kein networknt wegen MCP-Version-Konflikt.
 * Unterstützt: required, properties, type, minLength, maxLength, pattern, enum,
 *              minimum, maximum, minItems, maxItems, nullable, description.
 * Kein $ref-Support (bewusst — Schemas sind flach gehalten).
 *
 */
@Component
public class SchemaValidationService {

  private static final Logger log = LoggerFactory.getLogger(
    SchemaValidationService.class
  );
  private final ObjectMapper mapper = new ObjectMapper();
  private final Map<String, JsonNode> schemas = new HashMap<>();
  private final Map<String, Map<String, Pattern>> compiledPatterns =
    new HashMap<>();

  public record ValidationResult(boolean valid, List<String> errors) {
    public static ValidationResult ok() {
      return new ValidationResult(true, List.of());
    }

    public static ValidationResult fail(String... errors) {
      return new ValidationResult(false, List.of(errors));
    }
  }

  public SchemaValidationService() {
    loadSchemasFromClasspath();
    log.info(
      "Registered {} schemas with draft-07 subset validation",
      schemas.size()
    );
  }

  private void loadSchemasFromClasspath() {
    String[] schemaNames = {
      "cv-v1",
      "cv-v2",
      "company-profile-v1",
      "proposal-v1",
      "capability-statement-v1",
    };
    for (String name : schemaNames) {
      try {
        InputStream is = getClass()
          .getClassLoader()
          .getResourceAsStream("schemas/" + name + ".json");
        if (is != null) {
          String schemaJson = new String(
            is.readAllBytes(),
            StandardCharsets.UTF_8
          );
          registerSchema(name, schemaJson);
        } else {
          log.error("Schema resource not found: schemas/{}.json", name);
        }
      } catch (IOException e) {
        log.error("Failed to load schema: {}", name, e);
      }
    }
  }

  private void registerSchema(String key, String schemaJson) {
    try {
      JsonNode schema = mapper.readTree(schemaJson);
      schemas.put(key, schema);
      compilePatterns(key, schema);
    } catch (Exception e) {
      log.error("Failed to register schema: {}", key, e);
    }
  }

  private void compilePatterns(String key, JsonNode schema) {
    Map<String, Pattern> patterns = new HashMap<>();
    JsonNode props = schema.path("properties");
    if (props.isObject()) {
      compilePropertyPatterns(patterns, props, "");
    }
    if (!patterns.isEmpty()) {
      compiledPatterns.put(key, patterns);
    }
  }

  private void compilePropertyPatterns(
    Map<String, Pattern> patterns,
    JsonNode props,
    String prefix
  ) {
    var it = props.fields();
    while (it.hasNext()) {
      var entry = it.next();
      String path = prefix.isEmpty()
        ? entry.getKey()
        : prefix + "." + entry.getKey();
      JsonNode propSchema = entry.getValue();
      if (propSchema.has("pattern")) {
        try {
          patterns.put(
            path,
            Pattern.compile(propSchema.get("pattern").asText())
          );
        } catch (PatternSyntaxException e) {
          log.warn(
            "Invalid regex pattern in schema for {}: {}",
            path,
            e.getMessage()
          );
        }
      }
      // Recurse into objects/arrays
      if (
        "object".equals(propSchema.path("type").asText()) &&
        propSchema.has("properties")
      ) {
        compilePropertyPatterns(patterns, propSchema.get("properties"), path);
      }
    }
  }

  // ─── Public API ──────────────────────────────────────────

  public ValidationResult validate(String schemaKey, String jsonData) {
    JsonNode schema = schemas.get(schemaKey);
    if (schema == null) {
      return ValidationResult.fail(
        "UNKNOWN_SCHEMA: " +
          schemaKey +
          " (available: " +
          schemas.keySet() +
          ")"
      );
    }

    JsonNode data;
    try {
      data = mapper.readTree(jsonData);
    } catch (Exception e) {
      return ValidationResult.fail("INVALID_JSON: " + e.getMessage());
    }

    var errors = new ArrayList<String>();
    validateNode(data, schema, "", errors, schemaKey);

    boolean valid = errors.isEmpty();
    if (!valid) {
      log.warn(
        "Schema validation FAILED: {} — {} errors",
        schemaKey,
        errors.size()
      );
      errors.forEach(e -> log.debug("  {}", e));
    }
    return new ValidationResult(valid, errors);
  }

  public boolean schemaExists(String schemaKey) {
    return schemas.containsKey(schemaKey);
  }

  public Set<String> availableSchemas() {
    return Collections.unmodifiableSet(schemas.keySet());
  }

  public String schemaForArtifactType(String artifactType) {
    return switch (artifactType) {
      case "CV" -> "cv-v2";
      case "COMPANY_PROFILE" -> "company-profile-v1";
      case "PROPOSAL" -> "proposal-v1";
      case "CAPABILITY_STATEMENT" -> "capability-statement-v1";
      default -> "cv-v1";
    };
  }

  // ─── Recursive node validation ───────────────────────────

  private void validateNode(
    JsonNode data,
    JsonNode schema,
    String path,
    List<String> errors,
    String schemaKey
  ) {
    // type check
    if (schema.has("type")) {
      String expectedType = schema.get("type").asText();
      if (!matchesType(data, expectedType)) {
        errors.add(
          path(
            path,
            "WRONG_TYPE: expected " + expectedType + ", got " + nodeType(data)
          )
        );
        return;
      }
    }

    if (data.isObject()) {
      validateObject(data, schema, path, errors, schemaKey);
    } else if (data.isArray() && schema.has("items")) {
      validateArray(data, schema, path, errors, schemaKey);
    }

    // scalar constraints
    if (data.isTextual()) {
      validateStringConstraints(data, schema, path, errors);
    }
    if (data.isNumber() && !data.isNull()) {
      validateNumberConstraints(data, schema, path, errors);
    }
  }

  private void validateObject(
    JsonNode data,
    JsonNode schema,
    String path,
    List<String> errors,
    String schemaKey
  ) {
    // required fields
    JsonNode required = schema.get("required");
    if (required != null && required.isArray()) {
      for (JsonNode field : required) {
        String name = field.asText();
        if (!data.has(name) || data.get(name).isNull()) {
          errors.add(path(path, "MISSING_REQUIRED: " + name));
        }
      }
    }

    // properties
    JsonNode properties = schema.get("properties");
    if (properties != null && properties.isObject()) {
      var it = properties.fields();
      while (it.hasNext()) {
        var entry = it.next();
        String name = entry.getKey();
        JsonNode propSchema = entry.getValue();
        JsonNode value = data.get(name);
        if (value != null && !value.isNull()) {
          validateNode(
            value,
            propSchema,
            path.isEmpty() ? name : path + "." + name,
            errors,
            schemaKey
          );
        } else if (propSchema.has("const")) {
          errors.add(path(path + "." + name, "MISSING_CONST"));
        }
      }
    }

    // patternProperties (apply regex patterns to matching property names)
    JsonNode patternProps = schema.get("patternProperties");
    if (patternProps != null && patternProps.isObject()) {
      var ppIt = patternProps.fields();
      var dataIt = data.fields();
      while (dataIt.hasNext()) {
        var dataEntry = dataIt.next();
        String fieldName = dataEntry.getKey();
        // Re-iterate patternProperties to find matches
        var ppIt2 = patternProps.fields();
        while (ppIt2.hasNext()) {
          var ppEntry = ppIt2.next();
          try {
            if (
              Pattern.compile(ppEntry.getKey()).matcher(fieldName).matches()
            ) {
              validateNode(
                dataEntry.getValue(),
                ppEntry.getValue(),
                path.isEmpty() ? fieldName : path + "." + fieldName,
                errors,
                schemaKey
              );
            }
          } catch (PatternSyntaxException ignored) {}
        }
      }
    }
  }

  private void validateArray(
    JsonNode data,
    JsonNode schema,
    String path,
    List<String> errors,
    String schemaKey
  ) {
    // minItems
    if (
      schema.has("minItems") && data.size() < schema.get("minItems").asInt()
    ) {
      errors.add(
        path(
          path,
          "MIN_ITEMS: needs at least " + schema.get("minItems").asInt()
        )
      );
    }
    // maxItems
    if (
      schema.has("maxItems") && data.size() > schema.get("maxItems").asInt()
    ) {
      errors.add(
        path(path, "MAX_ITEMS: max " + schema.get("maxItems").asInt())
      );
    }
    // items validation
    JsonNode itemSchema = schema.get("items");
    if (itemSchema != null) {
      for (int i = 0; i < data.size(); i++) {
        validateNode(
          data.get(i),
          itemSchema,
          path + "[" + i + "]",
          errors,
          schemaKey
        );
      }
    }
  }

  private void validateStringConstraints(
    JsonNode data,
    JsonNode schema,
    String path,
    List<String> errors
  ) {
    String value = data.asText();
    if (
      schema.has("minLength") &&
      value.length() < schema.get("minLength").asInt()
    ) {
      errors.add(
        path(
          path,
          "MIN_LENGTH: " +
            value.length() +
            " < " +
            schema.get("minLength").asInt()
        )
      );
    }
    if (
      schema.has("maxLength") &&
      value.length() > schema.get("maxLength").asInt()
    ) {
      errors.add(
        path(
          path,
          "MAX_LENGTH: " +
            value.length() +
            " > " +
            schema.get("maxLength").asInt()
        )
      );
    }
    if (schema.has("pattern")) {
      try {
        if (
          !Pattern.compile(schema.get("pattern").asText())
            .matcher(value)
            .matches()
        ) {
          errors.add(
            path(
              path,
              "PATTERN_MISMATCH: '" +
                value +
                "' does not match " +
                schema.get("pattern").asText()
            )
          );
        }
      } catch (PatternSyntaxException e) {
        errors.add(path(path, "INVALID_SCHEMA_PATTERN: " + e.getMessage()));
      }
    }
    if (schema.has("enum")) {
      JsonNode enumValues = schema.get("enum");
      boolean matched = false;
      for (JsonNode ev : enumValues) {
        if (ev.asText().equals(value)) {
          matched = true;
          break;
        }
      }
      if (!matched) {
        var vals = new ArrayList<String>();
        enumValues.forEach(e -> vals.add(e.asText()));
        errors.add(path(path, "ENUM_MISMATCH: '" + value + "' not in " + vals));
      }
    }
  }

  private void validateNumberConstraints(
    JsonNode data,
    JsonNode schema,
    String path,
    List<String> errors
  ) {
    double value = data.asDouble();
    if (schema.has("minimum") && value < schema.get("minimum").asDouble()) {
      errors.add(
        path(
          path,
          "MINIMUM: " + value + " < " + schema.get("minimum").asDouble()
        )
      );
    }
    if (schema.has("maximum") && value > schema.get("maximum").asDouble()) {
      errors.add(
        path(
          path,
          "MAXIMUM: " + value + " > " + schema.get("maximum").asDouble()
        )
      );
    }
  }

  private boolean matchesType(JsonNode node, String type) {
    return switch (type) {
      case "string" -> node.isTextual();
      case "array" -> node.isArray();
      case "object" -> node.isObject();
      case "integer" -> node.isIntegralNumber();
      case "number" -> node.isNumber();
      case "boolean" -> node.isBoolean();
      case "null" -> node.isNull();
      default -> true;
    };
  }

  private String nodeType(JsonNode node) {
    if (node.isTextual()) return "string";
    if (node.isArray()) return "array";
    if (node.isObject()) return "object";
    if (node.isIntegralNumber()) return "integer";
    if (node.isNumber()) return "number";
    if (node.isBoolean()) return "boolean";
    if (node.isNull()) return "null";
    return "unknown";
  }

  private static String path(String base, String message) {
    return base.isEmpty() ? message : base + ": " + message;
  }

  // ─── Legacy compat ───────────────────────────────────────

  public ValidationResult validateRequirements(
    ExtractionService.ExtractedRequirements req
  ) {
    var errors = new ArrayList<String>();
    if (req.title() == null || req.title().isBlank()) errors.add(
      "MISSING_TITLE"
    );
    if (
      req.requiredSkills() == null || req.requiredSkills().isEmpty()
    ) errors.add("MISSING_SKILLS");
    return new ValidationResult(errors.isEmpty(), errors);
  }
}
