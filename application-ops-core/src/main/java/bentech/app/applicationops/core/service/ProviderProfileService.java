// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.event.ProviderProfileCreatedEvent;
import bentech.app.applicationops.core.repository.ProviderProfileRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProviderProfileService {

  private static final Logger log = LoggerFactory.getLogger(
    ProviderProfileService.class
  );
  private final ProviderProfileRepository repository;
  private final ApplicationEventPublisher eventPublisher;

  public ProviderProfileService(
    ProviderProfileRepository repository,
    ApplicationEventPublisher eventPublisher
  ) {
    this.repository = repository;
    this.eventPublisher = eventPublisher;
  }

  public ProviderProfile create(ProviderProfile profile) {
    log.info("Creating ProviderProfile: type={}", profile.getType());
    var saved = repository.save(profile);
    eventPublisher.publishEvent(
      new ProviderProfileCreatedEvent(
        saved.getId(),
        saved.getType().name(),
        Instant.now()
      )
    );
    return saved;
  }

  @Transactional(readOnly = true)
  public Optional<ProviderProfile> findById(UUID id) {
    return repository.findById(id);
  }

  @Transactional(readOnly = true)
  public List<ProviderProfile> findByType(ProviderType type) {
    return repository.findByType(type);
  }

  @Transactional(readOnly = true)
  public List<ProviderProfile> findActive() {
    return repository.findByStatus(ProfileStatus.ACTIVE);
  }

  @Transactional(readOnly = true)
  public List<ProviderProfile> findAll() {
    return repository.findAll();
  }

  @Transactional(readOnly = true)
  public Page<ProviderProfile> findAll(Pageable pageable) {
    return repository.findAllBy(pageable);
  }

  @Transactional(readOnly = true)
  public Page<ProviderProfile> findByType(
    ProviderType type,
    Pageable pageable
  ) {
    return repository.findByType(type, pageable);
  }

  public ProviderProfile update(UUID id, ProviderProfile update) {
    var existing = repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("ProviderProfile not found: " + id)
      );

    if (update.getType() != null) existing.setType(update.getType());
    if (update.getFullName() != null) existing.setFullName(
      update.getFullName()
    );
    if (update.getCurrentRole() != null) existing.setCurrentRole(
      update.getCurrentRole()
    );
    if (update.getSeniority() != null) existing.setSeniority(
      update.getSeniority()
    );
    if (update.getSkills() != null) existing.setSkills(update.getSkills());
    if (update.getCertifications() != null) existing.setCertifications(
      update.getCertifications()
    );
    if (update.getYearsOfExperience() != null) existing.setYearsOfExperience(
      update.getYearsOfExperience()
    );
    if (update.getCompanyName() != null) existing.setCompanyName(
      update.getCompanyName()
    );
    if (update.getCompanyDescription() != null) existing.setCompanyDescription(
      update.getCompanyDescription()
    );
    if (update.getCompanyWebsite() != null) existing.setCompanyWebsite(
      update.getCompanyWebsite()
    );
    if (update.getTeamSize() != null) existing.setTeamSize(
      update.getTeamSize()
    );
    if (update.getServiceCategories() != null) existing.setServiceCategories(
      update.getServiceCategories()
    );
    if (update.getIndustries() != null) existing.setIndustries(
      update.getIndustries()
    );
    if (update.getSummary() != null) existing.setSummary(update.getSummary());
    if (update.getTags() != null) existing.setTags(update.getTags());
    if (update.getStatus() != null) existing.setStatus(update.getStatus());

    log.info("Updating ProviderProfile: id={}", id);
    return repository.save(existing);
  }

  public void deactivate(UUID id) {
    var profile = repository
      .findById(id)
      .orElseThrow(() ->
        new IllegalArgumentException("ProviderProfile not found: " + id)
      );
    profile.setStatus(ProfileStatus.INACTIVE);
    repository.save(profile);
    log.info("Deactivated ProviderProfile: id={}", id);
  }
}
