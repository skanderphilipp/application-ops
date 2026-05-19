// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

/**
 * REST API for listing and creating {@link bentech.app.applicationops.core.domain.ProjectOffer}
 * entities representing inbound project opportunities.
 * <p>
 */

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import bentech.app.applicationops.core.service.MatchingService;
import bentech.app.applicationops.core.service.ProjectOfferService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/offers")
public class ProjectOfferController {

  private final ProjectOfferService service;
  private final MatchingService matchingService;
  private final ObjectMapper mapper = new ObjectMapper();

  public ProjectOfferController(
    ProjectOfferService service,
    @org.springframework.beans.factory.annotation.Autowired(
      required = false
    ) MatchingService matchingService
  ) {
    this.service = service;
    this.matchingService = matchingService;
  }

  @PostMapping
  public ResponseEntity<ProjectOffer> create(
    @Valid @RequestBody ProjectOffer offer
  ) {
    return ResponseEntity.ok(service.create(offer));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ProjectOffer> getById(@PathVariable UUID id) {
    return service
      .findById(id)
      .map(ResponseEntity::ok)
      .orElse(ResponseEntity.notFound().build());
  }

  @GetMapping
  public ResponseEntity<Page<ProjectOffer>> list(
    @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
  ) {
    return ResponseEntity.ok(service.findAll(pageable));
  }

  /**
   * Promote a NO_MATCH or NEW offer to MATCHABLE.
   * Human overrule: "this offer IS relevant despite the algorithm's score."
   */
  @PostMapping("/{id}/promote")
  public ResponseEntity<ProjectOffer> promote(@PathVariable UUID id) {
    return ResponseEntity.ok(service.promote(id));
  }

  /**
   * Dismiss an offer as IRRELEVANT.
   * Human overrule: "never show this offer again."
   * Excluded from all matching runs and CRM syncs permanently.
   */
  @PostMapping("/{id}/dismiss")
  public ResponseEntity<ProjectOffer> dismiss(@PathVariable UUID id) {
    return ResponseEntity.ok(service.dismiss(id));
  }

  /**
   * Trigger matching for an offer against all providers.
   * Uses semantic skill expansion when available.
   */
  @PostMapping("/{id}/match")
  public ResponseEntity<Map<String, Object>> match(@PathVariable UUID id) {
    if (matchingService == null) {
      return ResponseEntity.status(503).body(
        Map.of("error", "Matching service not available")
      );
    }
    var offer = service.findById(id).orElse(null);
    if (offer == null) return ResponseEntity.notFound().build();

    try {
      var skills = new ArrayList<String>();
      if (offer.getRequirements() != null) {
        var node = mapper.readTree(offer.getRequirements());
        var skillsNode = node.get("requiredSkills");
        if (skillsNode != null && skillsNode.isArray()) {
          skillsNode.forEach(s -> skills.add(s.asText()));
        }
      }
      String summary =
        offer.getTitle() +
        " " +
        (offer.getDescription() != null ? offer.getDescription() : "");
      var run = matchingService.matchOffer(id, summary, skills, 10);

      if (run.getReturnedResults() != null && run.getReturnedResults() > 0) {
        offer.setStatus(OfferStatus.MATCHABLE);
      } else {
        offer.setStatus(OfferStatus.NO_MATCH);
      }

      return ResponseEntity.ok(
        Map.of(
          "offerId",
          id.toString(),
          "status",
          offer.getStatus().name(),
          "totalCandidates",
          run.getTotalCandidates(),
          "returnedResults",
          run.getReturnedResults()
        )
      );
    } catch (Exception e) {
      return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
    }
  }

  /**
   * List offers by status. Used by CRM connector to find MATCHABLE offers.
   */
  @GetMapping("/status/{status}")
  public ResponseEntity<List<ProjectOffer>> listByStatus(
    @PathVariable String status
  ) {
    return ResponseEntity.ok(
      service.findByStatus(OfferStatus.valueOf(status.toUpperCase()))
    );
  }
}
