// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.FeedbackInsight;
import bentech.app.applicationops.core.domain.FeedbackItem;
import bentech.app.applicationops.core.repository.FeedbackInsightRepository;
import bentech.app.applicationops.core.repository.FeedbackItemRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

  @Mock
  private FeedbackItemRepository feedbackRepo;

  @Mock
  private FeedbackInsightRepository insightRepo;

  private FeedbackService service;
  private final UUID caseId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new FeedbackService(feedbackRepo, insightRepo);
  }

  @Test
  @DisplayName("FeedbackItem speichern")
  void storeFeedback() {
    var feedback = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome("LOST")
      .setPrimaryReason("BUDGET")
      .setMissingSkills(List.of("kubernetes"))
      .setRating(3);
    when(feedbackRepo.save(any())).thenAnswer(i -> i.getArgument(0));

    var stored = service.store(feedback);

    assertThat(stored.getCaseId()).isEqualTo(caseId);
    assertThat(stored.getOutcome()).isEqualTo("LOST");
    assertThat(stored.getPrimaryReason()).isEqualTo("BUDGET");
    verify(feedbackRepo).save(feedback);
  }

  @Test
  @DisplayName("Feedback nach Case-ID finden")
  void findByCase() {
    var item = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome("WON")
      .setRating(5);
    when(feedbackRepo.findByCaseIdOrderByCreatedAtDesc(caseId))
      .thenReturn(List.of(item));

    var results = service.findByCase(caseId);

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getOutcome()).isEqualTo("WON");
  }

  @Test
  @DisplayName("Analyze — erkennt Skill-Gaps und Overclaims")
  void analyzeReturnsInsights() {
    var feedback = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome("LOST")
      .setMissingSkills(List.of("kubernetes", "docker"))
      .setOverclaimedSkills(List.of("aws"))
      .setRating(3);

    when(insightRepo.findByInsightTypeAndSkillConceptId(anyString(), anyString()))
      .thenReturn(Optional.empty());
    when(insightRepo.save(any())).thenAnswer(i -> i.getArgument(0));

    var insights = service.analyze(feedback);

    assertThat(insights).isNotEmpty();
    assertThat(insights).anyMatch(s -> s.contains("kubernetes"));
    assertThat(insights).anyMatch(s -> s.contains("docker"));
    assertThat(insights).anyMatch(s -> s.contains("overclaimed"));
  }

  @Test
  @DisplayName("Analyze — hoher Rating + LOST → Kalibrierungswarnung")
  void analyzeHighRatingLost() {
    var feedback = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome("LOST")
      .setRating(4);

    var insights = service.analyze(feedback);

    assertThat(insights)
      .anyMatch(s -> s.contains("scoring calibration"));
  }

  @Test
  @DisplayName("Analyze — WON mit Rating 5 → keine Kalibrierungswarnung")
  void analyzeWonNoCalibrationWarning() {
    var feedback = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome("WON")
      .setRating(5);

    var insights = service.analyze(feedback);

    assertThat(insights)
      .noneMatch(s -> s.contains("scoring calibration"));
  }

  @Test
  @DisplayName("Skill-Gaps abrufen")
  void getSkillGaps() {
    var lostFeedback = new FeedbackItem()
      .setCaseId(caseId)
      .setOutcome("LOST")
      .setMissingSkills(List.of("kubernetes", "docker"));
    when(feedbackRepo.findLostFeedback()).thenReturn(List.of(lostFeedback));

    var gaps = service.getSkillGaps();

    assertThat(gaps).hasSize(2);
    assertThat(gaps).extracting(m -> m.get("skill"))
      .containsExactlyInAnyOrder("kubernetes", "docker");
  }

  @Test
  @DisplayName("Gründe (reasons) abrufen mit Prozentangaben")
  void getReasons() {
    when(feedbackRepo.count()).thenReturn(10L);
    when(feedbackRepo.countByReason()).thenReturn(
      List.of(new Object[] { "BUDGET", 6L }, new Object[] { "SKILL_GAP", 4L })
    );

    var reasons = service.getReasons();

    assertThat(reasons).hasSize(2);
    assertThat(reasons.get(0)).containsKeys("reason", "count", "pct");
    assertThat(reasons.get(0).get("reason")).isEqualTo("BUDGET");
    assertThat((Long) reasons.get(0).get("count")).isEqualTo(6L);
  }
}
