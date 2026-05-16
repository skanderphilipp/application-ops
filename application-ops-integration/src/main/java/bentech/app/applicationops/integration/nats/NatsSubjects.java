// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.integration.nats;

/**
 * NATS JetStream Subjects für ApplicationOps Engine.
 *
 */
public final class NatsSubjects {

  private NatsSubjects() {}

  // ── Document Pipeline ──────────────────────────────────
  /** Request: Parse document (PDF/DOCX) → Markdown */
  public static final String DOCUMENT_PARSE = "document.parse";
  /** Response: Parsed markdown ready for LLM extraction */
  public static final String DOCUMENT_PARSED = "document.parsed";

  // ── Artifact Render Pipeline ────────────────────────────
  /** Request: Render StructuredArtifact → PDF/DOCX via Typst */
  public static final String ARTIFACT_RENDER = "artifact.render";
  /** Response: Rendered artifact URL in MinIO */
  public static final String ARTIFACT_RENDERED = "artifact.rendered";

  // ── Case Events ────────────────────────────────────────
  /** Case status changed */
  public static final String CASE_STATUS_CHANGED = "case.status.changed";
  /** Case completed (won/lost) */
  public static final String CASE_COMPLETED = "case.completed";

  // ── Stream Names ───────────────────────────────────────
  public static final String STREAM_DOCUMENTS = "DOCUMENTS";
  public static final String STREAM_ARTIFACTS = "ARTIFACTS";
  public static final String STREAM_CASES = "CASES";
}
