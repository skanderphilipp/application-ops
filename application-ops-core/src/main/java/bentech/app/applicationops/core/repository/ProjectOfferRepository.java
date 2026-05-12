// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectOfferRepository
  extends JpaRepository<ProjectOffer, UUID>
{
  List<ProjectOffer> findByStatus(OfferStatus status);

  // Paginated variants
  Page<ProjectOffer> findAllBy(Pageable pageable);

  Page<ProjectOffer> findByStatus(OfferStatus status, Pageable pageable);
}
