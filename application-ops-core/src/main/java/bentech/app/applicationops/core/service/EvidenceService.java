// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.EvidenceItem;
import bentech.app.applicationops.core.domain.SkillEvidence;
import bentech.app.applicationops.core.domain.enums.EvidenceType;
import bentech.app.applicationops.core.domain.enums.SkillRecency;
import bentech.app.applicationops.core.domain.enums.SkillStrength;
import bentech.app.applicationops.core.repository.EvidenceItemRepository;
import bentech.app.applicationops.core.repository.SkillEvidenceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Verwaltet EvidenceItems und SkillEvidence.
 * Jede Fähigkeitsbehauptung muss durch Evidence belegt sein.
 */
@Service
@Transactional
public class EvidenceService {

    private static final Logger log = LoggerFactory.getLogger(EvidenceService.class);
    private final EvidenceItemRepository evidenceRepo;
    private final SkillEvidenceRepository skillRepo;

    public EvidenceService(EvidenceItemRepository evidenceRepo, SkillEvidenceRepository skillRepo) {
        this.evidenceRepo = evidenceRepo;
        this.skillRepo = skillRepo;
    }

    // --- Evidence Items ---

    public EvidenceItem createEvidence(UUID providerProfileId, EvidenceType type,
                                        String title, String description,
                                        List<String> skillConceptIds, Double confidence) {
        var evidence = new EvidenceItem()
            .setProviderProfileId(providerProfileId)
            .setEvidenceType(type)
            .setTitle(title)
            .setDescription(description)
            .setRelatedSkillConceptIds(skillConceptIds)
            .setConfidence(confidence != null ? confidence : 1.0);
        log.info("Created evidence: type={}, title={}, providerId={}", type, title, providerProfileId);
        return evidenceRepo.save(evidence);
    }

    @Transactional(readOnly = true)
    public List<EvidenceItem> findByProvider(UUID providerProfileId) {
        return evidenceRepo.findByProviderProfileId(providerProfileId);
    }

    // --- Skill Evidence ---

    public SkillEvidence assertSkill(UUID providerProfileId, String skillConceptId,
                                      SkillStrength strength, SkillRecency recency,
                                      List<UUID> evidenceItemIds, Double confidence) {
        // Upsert: bestehenden Eintrag überschreiben oder neuen anlegen
        var existing = skillRepo.findByProviderProfileIdAndSkillConceptId(providerProfileId, skillConceptId);
        SkillEvidence se;
        if (existing.isPresent()) {
            se = existing.get();
            se.setStrength(strength);
            se.setRecency(recency);
            se.setEvidenceItemIds(evidenceItemIds);
            se.setConfidence(confidence != null ? confidence : 1.0);
            log.info("Updated skill evidence: skill={}, strength={}", skillConceptId, strength);
        } else {
            se = new SkillEvidence()
                .setProviderProfileId(providerProfileId)
                .setSkillConceptId(skillConceptId)
                .setStrength(strength)
                .setRecency(recency != null ? recency : SkillRecency.CURRENT)
                .setEvidenceItemIds(evidenceItemIds)
                .setConfidence(confidence != null ? confidence : 1.0);
            log.info("Created skill evidence: skill={}, strength={}", skillConceptId, strength);
        }
        return skillRepo.save(se);
    }

    @Transactional(readOnly = true)
    public List<SkillEvidence> findSkillsByProvider(UUID providerProfileId) {
        return skillRepo.findByProviderProfileId(providerProfileId);
    }

    @Transactional(readOnly = true)
    public Optional<SkillEvidence> findSkill(UUID providerProfileId, String skillConceptId) {
        return skillRepo.findByProviderProfileIdAndSkillConceptId(providerProfileId, skillConceptId);
    }
}
