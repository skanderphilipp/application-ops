// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import bentech.app.applicationops.core.event.ProviderMatchedEvent;
import bentech.app.applicationops.core.event.ProviderProfileCreatedEvent;
import bentech.app.applicationops.core.repository.ProjectOfferRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled and event-driven matching for the Match-First Architecture.
 *
 * <p>Three triggers:
 * <ol>
 *   <li><b>Nightly full-sweep</b> — at 02:00 UTC, matches all active offers
 *       against all active providers, computing a complete score matrix.</li>
 *   <li><b>Daily sweep</b> — re-matches all NO_MATCH offers at 03:00 UTC.
 *       New providers may have been added since the offer was ingested.</li>
 *   <li><b>Provider onboarded</b> — when a new ProviderProfile is created,
 *       immediately match against all active offers to find new opportunities.</li>
 * </ol>
 *
 */
@Component
public class ScheduledMatchingService {

  private static final Logger log = LoggerFactory.getLogger(
    ScheduledMatchingService.class
  );

  private final ProjectOfferRepository offerRepo;
  private final MatchingService matchingService;
  private final ApplicationEventPublisher eventPublisher;
  private final ObjectMapper mapper = new ObjectMapper();

  public ScheduledMatchingService(
    ProjectOfferRepository offerRepo,
    MatchingService matchingService,
    ApplicationEventPublisher eventPublisher
  ) {
    this.offerRepo = offerRepo;
    this.matchingService = matchingService;
    this.eventPublisher = eventPublisher;
  }

  /**
   * Nightly full-sweep: match ALL active offers against ALL active providers.
   * Stores complete score matrix enabling both directions:
   * - "which providers match this offer?" (offer-centric)
   * - "which offers match this provider?" (provider-centric)
   *
   * <p>Runs at 02:00 UTC (before the 03:00 re-match of NO_MATCH offers).
   */
  @Scheduled(cron = "0 0 2 * * ?")
  public void nightlyFullSweep() {
    var offers = offerRepo.findAll();
    log.info("Starting nightly full-sweep: {} offers", offers.size());

    int totalMatches = 0;
    for (var offer : offers) {
      if (offer.getStatus() == OfferStatus.IRRELEVANT) continue;

      try {
        var skills = extractSkills(offer);
        if (skills.isEmpty()) continue;

        String summary =
          offer.getTitle() +
          " " +
          (offer.getDescription() != null ? offer.getDescription() : "");
        var run = matchingService.matchOfferFullSweep(
          offer.getId(),
          summary,
          skills,
          50
        );

        totalMatches +=
          run.getReturnedResults() != null ? run.getReturnedResults() : 0;
      } catch (Exception e) {
        log.warn(
          "Full-sweep failed for offer {}: {}",
          offer.getId(),
          e.getMessage()
        );
      }
    }

    log.info(
      "Nightly full-sweep complete: {} total matches across {} offers",
      totalMatches,
      offers.size()
    );
  }

  /**
   * Daily re-match of NO_MATCH offers.
   * New providers may have been added since ingestion.
   */
  @Scheduled(cron = "0 0 3 * * ?")
  public void rematchNoMatchOffers() {
    var offers = offerRepo.findByStatus(OfferStatus.NO_MATCH);
    log.info("Starting daily re-match: {} NO_MATCH offers", offers.size());

    int promoted = 0;
    for (var offer : offers) {
      try {
        var skills = extractSkills(offer);
        if (skills.isEmpty()) continue;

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

        if (run.getReturnedResults() != null && run.getReturnedResults() > 0) {
          offer.setStatus(OfferStatus.MATCHABLE);
          offerRepo.save(offer);
          promoted++;
          log.info(
            "Re-match PROMOTED: offerId={}, matches={}",
            offer.getId(),
            run.getReturnedResults()
          );
        }
      } catch (Exception e) {
        log.warn(
          "Re-match failed for offer {}: {}",
          offer.getId(),
          e.getMessage()
        );
      }
    }

    log.info(
      "Daily re-match complete: {} promoted out of {}",
      promoted,
      offers.size()
    );
  }

  /**
   * When a new provider is created, match against all MATCHABLE + NEW offers.
   * The new provider may be a perfect fit for offers that previously had no match.
   * Publishes a {@link ProviderMatchedEvent} for symmetric matching.
   */
  @EventListener
  public void onProviderCreated(ProviderProfileCreatedEvent event) {
    log.info(
      "New provider onboarded: providerId={}, type={} — triggering reverse match",
      event.providerId(),
      event.providerType()
    );

    var offers = offerRepo.findAll();
    int newMatches = 0;
    List<UUID> matchedOfferIds = new ArrayList<>();

    for (var offer : offers) {
      if (offer.getStatus() == OfferStatus.IRRELEVANT) continue;

      try {
        var skills = extractSkills(offer);
        if (skills.isEmpty()) continue;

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
          run.getReturnedResults() != null &&
          run.getReturnedResults() > 0 &&
          offer.getStatus() != OfferStatus.MATCHABLE
        ) {
          matchedOfferIds.add(offer.getId());
          offer.setStatus(OfferStatus.MATCHABLE);
          offerRepo.save(offer);
          newMatches++;
        }
      } catch (Exception e) {
        log.warn(
          "Reverse match failed for offer {}: {}",
          offer.getId(),
          e.getMessage()
        );
      }
    }

    if (!matchedOfferIds.isEmpty()) {
      eventPublisher.publishEvent(
        new ProviderMatchedEvent(
          event.providerId(),
          matchedOfferIds.size(),
          matchedOfferIds
        )
      );
      log.info(
        "Published ProviderMatchedEvent: providerId={}, offers={}",
        event.providerId(),
        matchedOfferIds.size()
      );
    }

    log.info(
      "Reverse match complete: {} offers promoted for new provider {}",
      newMatches,
      event.providerId()
    );
  }

  private List<String> extractSkills(ProjectOffer offer) {
    try {
      if (offer.getRequirements() == null) return List.of();
      var node = mapper.readTree(offer.getRequirements());
      var skills = new ArrayList<String>();
      var skillsNode = node.get("requiredSkills");
      if (skillsNode != null && skillsNode.isArray()) {
        skillsNode.forEach(s -> skills.add(s.asText()));
      }
      return skills;
    } catch (Exception e) {
      return List.of();
    }
  }
}
