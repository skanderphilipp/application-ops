// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.FeedbackItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FeedbackItemRepository extends JpaRepository<FeedbackItem, UUID> {

  List<FeedbackItem> findByCaseIdOrderByCreatedAtDesc(UUID caseId);

  @Query("SELECT f FROM FeedbackItem f WHERE f.outcome = 'LOST' ORDER BY f.createdAt DESC")
  List<FeedbackItem> findLostFeedback();

  @Query("SELECT f.primaryReason, COUNT(f) FROM FeedbackItem f GROUP BY f.primaryReason ORDER BY COUNT(f) DESC")
  List<Object[]> countByReason();

  @Query("SELECT f FROM FeedbackItem f ORDER BY f.createdAt DESC")
  List<FeedbackItem> findRecent(int limit);
}
