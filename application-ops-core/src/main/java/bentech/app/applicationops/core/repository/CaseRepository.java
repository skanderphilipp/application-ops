// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.Case;
import bentech.app.applicationops.core.domain.enums.CaseStatus;
import bentech.app.applicationops.core.domain.enums.CaseType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseRepository extends JpaRepository<Case, UUID> {
  List<Case> findByCaseTypeAndStatus(CaseType caseType, CaseStatus status);

  List<Case> findByProjectOfferId(UUID projectOfferId);

  List<Case> findByProviderProfileId(UUID providerProfileId);

  // Paginated variants
  Page<Case> findAllBy(Pageable pageable);

  Page<Case> findByProjectOfferId(UUID projectOfferId, Pageable pageable);

  Page<Case> findByProviderProfileId(UUID providerProfileId, Pageable pageable);

  Page<Case> findByCaseTypeAndStatus(
    CaseType caseType,
    CaseStatus status,
    Pageable pageable
  );
}
