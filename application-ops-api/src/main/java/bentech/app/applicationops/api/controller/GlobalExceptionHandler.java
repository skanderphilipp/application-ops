// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import bentech.app.applicationops.api.error.ProblemDetailBuilder;
import jakarta.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Centralized exception handling per RFC 7807 Problem Details.
 *
 * <p>Design principles:
 * <ul>
 *   <li>Never expose internal exception messages to clients</li>
 *   <li>Use structured {@link ProblemDetail} for all errors</li>
 *   <li>Log full stack traces server-side; return sanitized detail client-side</li>
 *   <li>Distinguish client errors (4xx) from server errors (5xx)</li>
 * </ul>
 *
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(
    GlobalExceptionHandler.class
  );

  // ─── 400 — Validation & Input Errors ────────────────────

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleValidation(
    MethodArgumentNotValidException ex,
    HttpServletRequest request
  ) {
    String detail = ex
      .getBindingResult()
      .getFieldErrors()
      .stream()
      .map(f -> f.getField() + ": " + f.getDefaultMessage())
      .collect(Collectors.joining("; "));
    log.warn("Validation failed on {}: {}", request.getRequestURI(), detail);
    return ResponseEntity.badRequest().body(
      ProblemDetailBuilder.invalidInput(detail, request.getRequestURI())
    );
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ProblemDetail> handleTypeMismatch(
    MethodArgumentTypeMismatchException ex,
    HttpServletRequest request
  ) {
    String detail =
      "Parameter '" +
      ex.getName() +
      "' must be of type " +
      (ex.getRequiredType() != null
        ? ex.getRequiredType().getSimpleName()
        : "unknown");
    log.warn(
      "Type mismatch on {}: {}",
      request.getRequestURI(),
      ex.getMessage()
    );
    return ResponseEntity.badRequest().body(
      ProblemDetailBuilder.invalidInput(detail, request.getRequestURI())
    );
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleNotReadable(
    HttpMessageNotReadableException ex,
    HttpServletRequest request
  ) {
    log.warn(
      "Malformed request body on {}: {}",
      request.getRequestURI(),
      ex.getMessage()
    );
    return ResponseEntity.badRequest().body(
      ProblemDetailBuilder.invalidInput(
        "Malformed request body",
        request.getRequestURI()
      )
    );
  }

  @ExceptionHandler(MissingServletRequestParameterException.class)
  public ResponseEntity<ProblemDetail> handleMissingParam(
    MissingServletRequestParameterException ex,
    HttpServletRequest request
  ) {
    log.warn(
      "Missing parameter on {}: {}",
      request.getRequestURI(),
      ex.getMessage()
    );
    return ResponseEntity.badRequest().body(
      ProblemDetailBuilder.invalidInput(
        "Required parameter '" + ex.getParameterName() + "' is missing",
        request.getRequestURI()
      )
    );
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ProblemDetail> handleIllegalArgument(
    IllegalArgumentException ex,
    HttpServletRequest request
  ) {
    log.warn(
      "Illegal argument on {}: {}",
      request.getRequestURI(),
      ex.getMessage()
    );
    // Only expose the message for IllegalArgumentException — these are programmer-controlled
    String detail = ex.getMessage() != null ? ex.getMessage() : "Invalid input";
    return ResponseEntity.badRequest().body(
      ProblemDetailBuilder.invalidInput(detail, request.getRequestURI())
    );
  }

  @ExceptionHandler(IllegalStateException.class)
  public ResponseEntity<ProblemDetail> handleIllegalState(
    IllegalStateException ex,
    HttpServletRequest request
  ) {
    log.warn(
      "Illegal state on {}: {}",
      request.getRequestURI(),
      ex.getMessage()
    );
    return ResponseEntity.status(HttpStatus.CONFLICT).body(
      ProblemDetailBuilder.conflict(
        ex.getMessage() != null ? ex.getMessage() : "State conflict",
        request.getRequestURI()
      )
    );
  }

  // ─── 500 — Unexpected Errors (sanitized) ────────────────

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleGeneric(
    Exception ex,
    HttpServletRequest request
  ) {
    log.error(
      "Unhandled exception on {}: {}",
      request.getRequestURI(),
      ex.getMessage(),
      ex
    );
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
      ProblemDetailBuilder.internalError(request.getRequestURI())
    );
  }
}
