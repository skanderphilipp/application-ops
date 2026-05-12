// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.FeedbackInsight;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackInsightRepository extends JpaRepository<FeedbackInsight, UUID> {

  Optional<FeedbackInsight> findByInsightTypeAndSkillConceptId(String type, String skillId);
}
