// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.dto;

import jakarta.validation.constraints.*;
import java.util.List;

/**
 * Request DTOs with Jakarta Validation for all controller endpoints
 * that previously accepted raw {@code Map<String, Object>}.
 *
 * <p>Spring Boot gold standard:
 * <ul>
 *   <li>{@code @Valid} on controller method parameters</li>
 *   <li>{@code @NotBlank}, {@code @NotNull}, {@code @Size}, {@code @Min}, {@code @Max}</li>
 *   <li>Validation errors handled by {@code GlobalExceptionHandler.handleValidation()}</li>
 * </ul>
 *
 */
public final class RequestDtos {

  private RequestDtos() {}

  // ─── Case ───────────────────────────────────────────────

  public record CreateCaseRequest(
    @NotBlank(message = "offerId is required") String offerId,

    @NotBlank(message = "caseType is required") String caseType
  ) {}

  public record CompleteMatchingRequest(
    @NotNull(message = "score is required")
    @Min(value = 0, message = "score must be >= 0")
    @Max(value = 1, message = "score must be <= 1")
    Double score,

    @NotBlank(message = "providerId is required") String providerId
  ) {}

  public record MatchRequest(
    @NotEmpty(message = "skills must not be empty") List<String> skills
  ) {}

  // ─── Evidence ───────────────────────────────────────────

  public record CreateEvidenceRequest(
    @NotBlank(message = "title is required")
    @Size(max = 500, message = "title must be <= 500 characters")
    String title,

    @Size(max = 5000, message = "description must be <= 5000 characters")
    String description,

    String evidenceType,

    List<String> skillConceptIds,

    Double confidence
  ) {}

  public record AssertSkillRequest(
    @NotBlank(message = "skillConceptId is required") String skillConceptId,

    String strength,

    String recency,

    List<String> evidenceItemIds,

    Double confidence
  ) {}

  // ─── Feedback ───────────────────────────────────────────

  public record RecordFeedbackRequest(
    @NotBlank(message = "outcome is required") String outcome,

    @NotBlank(message = "primaryReason is required")
    @Size(max = 2000, message = "primaryReason must be <= 2000 characters")
    String primaryReason,

    List<String> missingSkills,

    List<String> overclaimedSkills,

    @NotNull(message = "rating is required")
    @Min(value = 1, message = "rating must be between 1 and 5")
    @Max(value = 5, message = "rating must be between 1 and 5")
    Integer rating,

    @Size(max = 2000, message = "comment must be <= 2000 characters")
    String comment,

    String reviewerId
  ) {}

  // ─── Ingestion ──────────────────────────────────────────

  public record IngestOffersRequest(
    @NotEmpty(message = "offers must not be empty") List<OfferEntry> offers
  ) {
    public record OfferEntry(
      @NotBlank(message = "offer title is required") String title,

      @NotBlank(message = "offer description is required") String description
    ) {}
  }
}
