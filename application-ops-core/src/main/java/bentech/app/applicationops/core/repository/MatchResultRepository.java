// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.MatchResult;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchResultRepository
  extends JpaRepository<MatchResult, UUID>
{
  List<MatchResult> findByMatchRunIdOrderByOverallScoreDesc(UUID matchRunId);
  List<MatchResult> findByCaseIdOrderByOverallScoreDesc(UUID caseId);

  List<MatchResult> findByProviderProfileIdAndOverallScoreGreaterThanEqual(
    UUID providerProfileId,
    double overallScore
  );

  @Query(
    "SELECT DISTINCT mr.projectOfferId FROM MatchResult mr WHERE mr.providerProfileId = :providerId AND mr.overallScore >= :minScore"
  )
  List<UUID> findOfferIdsByProviderIdAndMinScore(
    @Param("providerId") UUID providerId,
    @Param("minScore") double minScore
  );
}
