// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import bentech.app.applicationops.api.config.RateLimit;
import bentech.app.applicationops.api.dto.RequestDtos.IngestOffersRequest;
import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferOrigin;
import bentech.app.applicationops.core.service.ProjectOfferService;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Inbound Ingestion Webhook — accepts offers from external systems.
 * Uses validated DTOs, no raw Maps.
 *
 */
@RestController
@RequestMapping("/api/v1/ingestion")
public class IngestionController {

  private final ProjectOfferService offerService;
  private final Clock clock;

  public IngestionController(ProjectOfferService offerService, Clock clock) {
    this.offerService = offerService;
    this.clock = clock;
  }

  @RateLimit(capacity = 5, refillPerMinute = 2, key = "ingestion:offers")
  @PostMapping("/offers")
  public ResponseEntity<Map<String, Object>> ingestOffers(
    @Valid @RequestBody IngestOffersRequest body
  ) {
    var imported = new ArrayList<UUID>();
    var errors = new ArrayList<Map<String, Object>>();

    for (var item : body.offers()) {
      try {
        var offer = offerService.create(
          new ProjectOffer()
            .setTitle(item.title())
            .setDescription(item.description())
            .setOrigin(OfferOrigin.INBOUND)
            .setReceivedAt(Instant.now(clock))
        );
        imported.add(offer.getId());
      } catch (Exception e) {
        errors.add(Map.of("title", item.title(), "reason", e.getMessage()));
      }
    }

    return ResponseEntity.ok(
      Map.of(
        "imported",
        imported.size(),
        "errors",
        errors,
        "importedIds",
        imported
      )
    );
  }
}
