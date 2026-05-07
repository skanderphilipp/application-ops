// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.domain;

/**
 * Thrown when CV parsing fails due to malformed input or processing errors.
 *
 */
public class CvParsingException extends RuntimeException {

  public CvParsingException(String message) {
    super(message);
  }

  public CvParsingException(String message, Throwable cause) {
    super(message, cause);
  }
}
