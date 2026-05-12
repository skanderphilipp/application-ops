// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.repository;

import bentech.app.applicationops.core.domain.EmailDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface EmailDraftRepository extends JpaRepository<EmailDraft, UUID> {

    List<EmailDraft> findByCaseId(UUID caseId);
}
