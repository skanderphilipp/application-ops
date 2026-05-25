// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.ai.ExtractionService;
import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferOrigin;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import bentech.app.applicationops.core.repository.ProjectOfferRepository;
import bentech.app.applicationops.core.service.MatchingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProjectOfferService {

  private static final Logger log = LoggerFactory.getLogger(
    ProjectOfferService.class
  );
  private final ProjectOfferRepository repository;
  private final ExtractionService extractionService;
  private final MatchingService matchingService;
  private final ObjectMapper mapper = new ObjectMapper();

  public ProjectOfferService(
    ProjectOfferRepository repository,
    @Autowired(required = false) ExtractionService extractionService,
    @Autowired(required = false) MatchingService matchingService
  ) {
    this.repository = repository;
    this.extractionService = extractionService;
    this.matchingService = matchingService;
  }

  public ProjectOffer create(ProjectOffer offer) {
    log.info(
      "Creating ProjectOffer: title={}, origin={}",
      offer.getTitle(),
      offer.getOrigin()
    );

    // Auto-extract requirements from description via AI (Phase A: Match-First)
    if (
      extractionService != null &&
      offer.getDescription() != null &&
      offer.getRequirements() == null
    ) {
      try {
        var extracted = extractionService.extractRequirements(
          offer.getDescription()
        );
        if (
          extracted.title() != null ||
          (extracted.requiredSkills() != null &&
            !extracted.requiredSkills().isEmpty())
        ) {
          String json = mapper.writeValueAsString(extracted);
          offer.setRequirements(json);
          log.info(
            "AI-extracted requirements: {} skills, seniority={}",
            extracted.requiredSkills() != null
              ? extracted.requiredSkills().size()
              : 0,
            extracted.seniority()
          );
        }
      } catch (Exception e) {
        log.warn(
          "Failed to extract requirements from offer description: {}",
          e.getMessage()
        );
      }
    }

    // After AI extraction, run auto-match
    if (matchingService != null && offer.getRequirements() != null) {
      try {
        var reqNode = mapper.readTree(offer.getRequirements());
        var skills = new ArrayList<String>();
        var skillsNode = reqNode.get("requiredSkills");
        if (skillsNode != null && skillsNode.isArray()) {
          skillsNode.forEach(s -> skills.add(s.asText()));
        }
        if (!skills.isEmpty()) {
          String summary =
            offer.getTitle() +
            " " +
            (offer.getDescription() != null ? offer.getDescription() : "");
          var run = matchingService.matchOffer(
            offer.getId(),
            summary,
            skills,
            10
          );

          if (
            run.getReturnedResults() != null && run.getReturnedResults() > 0
          ) {
            offer.setStatus(OfferStatus.MATCHABLE);
            log.info(
              "Offer is MATCHABLE: offerId={}, matches={}",
              offer.getId(),
              run.getReturnedResults()
            );
          } else {
            offer.setStatus(OfferStatus.NO_MATCH);
            log.info("Offer is NO_MATCH: offerId={}", offer.getId());
          }
        }
      } catch (Exception e) {
        log.warn(
          "Auto-match failed for offer {}: {}",
          offer.getId(),
          e.getMessage()
        );
        offer.setStatus(OfferStatus.NEW);
      }
    } else {
      offer.setStatus(OfferStatus.NEW);
    }

    return repository.save(offer);
  }

  @Transactional(readOnly = true)
  public Optional<ProjectOffer> findById(UUID id) {
    return repository.findById(id);
  }

  @Transactional(readOnly = true)
  public List<ProjectOffer> findAll() {
    return repository.findAll();
  }

  @Transactional(readOnly = true)
  public Page<ProjectOffer> findAll(Pageable pageable) {
    return repository.findAllBy(pageable);
  }

  @Transactional(readOnly = true)
  public List<ProjectOffer> findByStatus(OfferStatus status) {
    return repository.findByStatus(status);
  }

  @Transactional(readOnly = true)
  public Page<ProjectOffer> findByStatus(
    OfferStatus status,
    Pageable pageable
  ) {
    return repository.findByStatus(status, pageable);
  }

  public ProjectOffer updateStatus(UUID id, OfferStatus status) {
    var offer = repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("ProjectOffer not found: " + id)
      );
    offer.setStatus(status);
    return repository.save(offer);
  }

  public ProjectOffer markWon(UUID id) {
    return updateStatus(id, OfferStatus.WON);
  }

  public ProjectOffer markLost(UUID id) {
    return updateStatus(id, OfferStatus.LOST);
  }

  public ProjectOffer promote(UUID id) {
    var offer = repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("ProjectOffer not found: " + id)
      );
    if (
      offer.getStatus() == OfferStatus.NO_MATCH ||
      offer.getStatus() == OfferStatus.NEW
    ) {
      offer.setStatus(OfferStatus.MATCHABLE);
      log.info("Offer promoted to MATCHABLE: offerId={}", id);
    }
    return repository.save(offer);
  }

  public ProjectOffer dismiss(UUID id) {
    var offer = repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("ProjectOffer not found: " + id)
      );
    offer.setStatus(OfferStatus.IRRELEVANT);
    log.info("Offer dismissed as IRRELEVANT: offerId={}", id);
    return repository.save(offer);
  }
}
