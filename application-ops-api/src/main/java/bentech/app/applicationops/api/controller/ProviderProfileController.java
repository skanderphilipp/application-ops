// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

/**
 * REST API for CRUD operations on {@link bentech.app.applicationops.core.domain.ProviderProfile}
 * entities, covering freelancers, agencies, and consultancies.
 * <p>
 */

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.service.MatchingService;
import bentech.app.applicationops.core.service.ProviderProfileService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/providers")
public class ProviderProfileController {

  private final ProviderProfileService service;
  private final MatchingService matchingService;

  public ProviderProfileController(
    ProviderProfileService service,
    MatchingService matchingService
  ) {
    this.service = service;
    this.matchingService = matchingService;
  }

  @PostMapping
  public ResponseEntity<ProviderProfile> create(
    @Valid @RequestBody ProviderProfile profile
  ) {
    return ResponseEntity.ok(service.create(profile));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ProviderProfile> getById(@PathVariable UUID id) {
    return service
      .findById(id)
      .map(ResponseEntity::ok)
      .orElse(ResponseEntity.notFound().build());
  }

  @GetMapping
  public ResponseEntity<Page<ProviderProfile>> list(
    @RequestParam(required = false) ProviderType type,
    @PageableDefault(size = 20, sort = "fullName") Pageable pageable
  ) {
    if (type != null) return ResponseEntity.ok(
      service.findByType(type, pageable)
    );
    return ResponseEntity.ok(service.findAll(pageable));
  }

  /**
   * Get all matching offers for a provider with scores and gaps.
   * Enables the provider-centric view: "which jobs match me?"
   */
  @GetMapping("/{id}/matches")
  public ResponseEntity<List<Map<String, Object>>> getMatches(
    @PathVariable UUID id,
    @RequestParam(defaultValue = "0.3") double minScore
  ) {
    var results = matchingService.findMatchesForProvider(id, minScore);
    return ResponseEntity.ok(
      results
        .stream()
        .map(r ->
          Map.<String, Object>of(
            "offerId",
            r.getProjectOfferId() != null
              ? r.getProjectOfferId().toString()
              : "",
            "overallScore",
            r.getOverallScore(),
            "requirementScore",
            r.getRequirementScore(),
            "experienceScore",
            r.getExperienceScore(),
            "capacityScore",
            r.getCapacityScore(),
            "matchingPoints",
            r.getMatchingPoints() != null ? r.getMatchingPoints() : List.of(),
            "gaps",
            r.getGaps() != null ? r.getGaps() : List.of(),
            "rationale",
            r.getMatchRationale() != null ? r.getMatchRationale() : ""
          )
        )
        .toList()
    );
  }

  /**
   * Aggregated skill gap analysis for a provider.
   * Returns skills ranked by how often they appear as gaps — the "what to learn" list.
   * Recruitment firms can use this to create personalized learning paths.
   */
  @GetMapping("/{id}/skill-gaps")
  public ResponseEntity<List<Map<String, Object>>> getSkillGaps(
    @PathVariable UUID id,
    @RequestParam(defaultValue = "0.3") double minScore
  ) {
    var gaps = matchingService.analyzeSkillGaps(id, minScore);
    return ResponseEntity.ok(
      gaps
        .stream()
        .map(g ->
          Map.<String, Object>of(
            "skill",
            g.getSkill(),
            "gapCount",
            g.getCount(),
            "avgScoreWhenMissing",
            Math.round(g.getAvgScoreWhenMissing() * 100.0) / 100.0,
            "impact",
            g.getCount() > 3 ? "HIGH" : g.getCount() > 1 ? "MEDIUM" : "LOW",
            "affectedOfferCount",
            g.getOfferIds().size()
          )
        )
        .toList()
    );
  }

  @PatchMapping("/{id}")
  public ResponseEntity<ProviderProfile> update(
    @PathVariable UUID id,
    @RequestBody ProviderProfile update
  ) {
    return ResponseEntity.ok(service.update(id, update));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
    service.deactivate(id);
    return ResponseEntity.noContent().build();
  }
}
