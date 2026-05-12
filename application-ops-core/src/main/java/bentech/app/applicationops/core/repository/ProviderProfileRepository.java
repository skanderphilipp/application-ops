// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProviderProfileRepository
  extends JpaRepository<ProviderProfile, UUID>
{
  List<ProviderProfile> findByType(ProviderType type);

  List<ProviderProfile> findByStatus(ProfileStatus status);

  // Paginated variants
  Page<ProviderProfile> findAllBy(Pageable pageable);

  Page<ProviderProfile> findByType(ProviderType type, Pageable pageable);

  Page<ProviderProfile> findByStatus(ProfileStatus status, Pageable pageable);

  @Query(
    value = """
    SELECT * FROM provider_profile
    WHERE status = 'ACTIVE'
    ORDER BY embedding <=> CAST(:queryEmbedding AS vector)
    LIMIT :limit
    """,
    nativeQuery = true
  )
  List<ProviderProfile> findSimilarByEmbedding(
    @Param("queryEmbedding") String queryEmbedding,
    @Param("limit") int limit
  );
}
