// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.SkillConcept;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillConceptRepository extends JpaRepository<SkillConcept, String> {
  Optional<SkillConcept> findBySkillNameIgnoreCase(String skillName);
}
