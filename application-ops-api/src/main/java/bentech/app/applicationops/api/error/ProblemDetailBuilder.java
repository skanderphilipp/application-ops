// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.error;

import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * RFC 7807 Problem Detail builder for consistent API error responses.
 *
 * <p>All errors follow:
 * <pre>
 * {
 *   "type": "https://api.application-ops.io/errors/invalid-input",
 *   "title": "Invalid Input",
 *   "status": 400,
 *   "detail": "Human-readable description",
 *   "instance": "/api/v1/providers",
 *   "timestamp": "2026-06-02T20:00:00Z"
 * }
 * </pre>
 *
 */
public final class ProblemDetailBuilder {

  private static final String BASE = "https://api.application-ops.io/errors";

  private ProblemDetailBuilder() {}

  public static ProblemDetail invalidInput(String detail, String instance) {
    return build(HttpStatus.BAD_REQUEST, "invalid-input", "Invalid Input", detail, instance);
  }

  public static ProblemDetail notFound(String entity, Object id, String instance) {
    return build(HttpStatus.NOT_FOUND, "not-found", "Resource Not Found",
        entity + " with id '" + id + "' not found", instance);
  }

  public static ProblemDetail conflict(String detail, String instance) {
    return build(HttpStatus.CONFLICT, "conflict", "State Conflict", detail, instance);
  }

  public static ProblemDetail unprocessable(String detail, String instance) {
    return build(HttpStatus.UNPROCESSABLE_ENTITY, "unprocessable",
        "Unprocessable Entity", detail, instance);
  }

  public static ProblemDetail internalError(String instance) {
    return build(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error",
        "Internal Server Error", "An unexpected error occurred. Please try again later.", instance);
  }

  public static ProblemDetail serviceUnavailable(String service, String instance) {
    return build(HttpStatus.SERVICE_UNAVAILABLE, "service-unavailable",
        "Service Unavailable", service + " is currently unavailable", instance);
  }

  private static ProblemDetail build(HttpStatus status, String code, String title,
      String detail, String instance) {
    ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
    p.setType(URI.create(BASE + "/" + code));
    p.setTitle(title);
    p.setInstance(URI.create(instance));
    p.setProperty("timestamp", Instant.now().toString());
    return p;
  }
}
