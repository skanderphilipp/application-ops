// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import bentech.app.applicationops.api.config.RateLimit;
import bentech.app.applicationops.api.dto.RequestDtos.*;
import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseType;
import bentech.app.applicationops.core.service.CaseService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST API for Case lifecycle management.
 * All request bodies use validated DTOs — no raw Map objects.
 *
 */
@RestController
@RequestMapping("/api/v1/cases")
public class CaseController {

  private final CaseService service;

  public CaseController(CaseService service) {
    this.service = service;
  }

  @RateLimit(capacity = 20, refillPerMinute = 10, key = "cases:create")
  @PostMapping
  public ResponseEntity<Case> create(
    @Valid @RequestBody CreateCaseRequest body
  ) {
    UUID offerId = UUID.fromString(body.offerId());
    CaseType caseType = CaseType.valueOf(body.caseType());
    return ResponseEntity.ok(service.createFromOffer(offerId, caseType));
  }

  @GetMapping("/{id}")
  public ResponseEntity<Case> getById(@PathVariable UUID id) {
    return service
      .findById(id)
      .map(ResponseEntity::ok)
      .orElse(ResponseEntity.notFound().build());
  }

  @GetMapping
  public ResponseEntity<Page<Case>> list(
    @RequestParam(required = false) UUID projectOfferId,
    @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
  ) {
    if (projectOfferId != null) return ResponseEntity.ok(
      service.findByOffer(projectOfferId, pageable)
    );
    return ResponseEntity.ok(service.findAll(pageable));
  }

  @PostMapping("/{id}/match")
  public ResponseEntity<Case> startMatching(@PathVariable UUID id) {
    return ResponseEntity.ok(service.startMatching(id));
  }

  @PostMapping("/{id}/assign-provider")
  public ResponseEntity<Case> assignProvider(
    @PathVariable UUID id,
    @Valid @RequestBody CompleteMatchingRequest body
  ) {
    UUID providerId = UUID.fromString(body.providerId());
    return ResponseEntity.ok(service.assignProvider(id, providerId));
  }

  @PostMapping("/{id}/start-document-generation")
  public ResponseEntity<Case> startDocumentGeneration(@PathVariable UUID id) {
    return ResponseEntity.ok(service.startDocumentGeneration(id));
  }

  @PostMapping("/{id}/submit-review")
  public ResponseEntity<Case> submitForReview(@PathVariable UUID id) {
    return ResponseEntity.ok(service.submitForReview(id));
  }

  @PostMapping("/{id}/approve")
  public ResponseEntity<Case> approve(@PathVariable UUID id) {
    return ResponseEntity.ok(service.approve(id));
  }

  @PostMapping("/{id}/request-changes")
  public ResponseEntity<Case> requestChanges(@PathVariable UUID id) {
    return ResponseEntity.ok(service.requestChanges(id));
  }

  @PostMapping("/{id}/submit")
  public ResponseEntity<Case> submit(@PathVariable UUID id) {
    return ResponseEntity.ok(service.submit(id));
  }

  @PostMapping("/{id}/won")
  public ResponseEntity<Case> markWon(@PathVariable UUID id) {
    return ResponseEntity.ok(service.markWon(id));
  }

  @PostMapping("/{id}/lost")
  public ResponseEntity<Case> markLost(@PathVariable UUID id) {
    return ResponseEntity.ok(service.markLost(id));
  }
}
