// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import java.util.List;
import org.junit.jupiter.api.*;

@DisplayName("WeightedOverlapStrategy")
class WeightedOverlapStrategyTest {

  private WeightedOverlapStrategy strategy;

  @BeforeEach
  void setUp() {
    strategy = new WeightedOverlapStrategy(0.6, 0.25, 0.15, 0.7, 1.15, 0.45, 0.20, 0.20, 0.15, 15.0, 0.30, 10.0, 0.30, 0.50);
  }

  @Test
  @DisplayName("Perfekter Match (alle Skills überlappen)")
  void perfectMatch() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(List.of("Java", "Spring Boot", "AWS"))
      .setYearsOfExperience(15)
      .setTeamSize(10);
    var required = List.of("Java", "Spring Boot", "AWS");

    double score = strategy.calculateScore(provider, required);

    assertThat(score).isGreaterThan(0.9);
  }

  @Test
  @DisplayName(
    "Kein Match (keine Skill-Überlappung, Score aus Erfahrung+Kapazität)"
  )
  void noMatch() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(List.of("COBOL", "Fortran"))
      .setYearsOfExperience(5);
    var required = List.of("Java", "Spring Boot");

    double score = strategy.calculateScore(provider, required);

    // Skill overlap = 0, but experience + capacity contribute ~0.13
    assertThat(score).isGreaterThan(0.0).isLessThan(0.2);
  }

  @Test
  @DisplayName("Partieller Match")
  void partialMatch() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(List.of("Java", "Python"))
      .setYearsOfExperience(8)
      .setTeamSize(5);
    var required = List.of("Java", "Spring Boot", "AWS");

    double score = strategy.calculateScore(provider, required);

    assertThat(score).isGreaterThan(0.0);
    assertThat(score).isLessThan(0.7);
  }

  @Test
  @DisplayName(
    "Provider ohne Skills → Skill-Score 0, Gesamtscore aus Erfahrung+Kapazität"
  )
  void providerWithNoSkills() {
    var provider = new ProviderProfile()
      .setType(ProviderType.CONSULTING_COMPANY)
      .setCompanyName("Acme Corp");
    var required = List.of("Java");

    double score = strategy.calculateScore(provider, required);

    // Skill overlap = 0, but default experience (0.3) + capacity (0.3) contribute
    assertThat(score).isGreaterThan(0.0).isLessThan(0.15);
  }

  @Test
  @DisplayName("Required-Skills leer → Standardwert 0.5")
  void requiredSkillsEmpty() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(List.of("Java", "Spring Boot"))
      .setYearsOfExperience(10);

    double score = strategy.calculateScore(provider, List.of());

    assertThat(score).isGreaterThan(0.4);
    assertThat(score).isLessThanOrEqualTo(1.0);
  }

  @Test
  @DisplayName("High-Overlap-Boost (Skill-Score über Threshold)")
  void highOverlapBoost() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(List.of("Java", "Spring Boot", "AWS", "Kubernetes", "Docker"))
      .setYearsOfExperience(15)
      .setTeamSize(10);
    var required = List.of("Java", "Spring Boot", "AWS", "Kubernetes");

    double score = strategy.calculateScore(provider, required);

    assertThat(score).isGreaterThan(0.9);
  }

  @Test
  @DisplayName("Teil-Match (1 von 3) → Score > 0")
  void oneOfThreeMatch() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(List.of("Java"))
      .setYearsOfExperience(5);
    var required = List.of("Java", "Python", "Go");

    double score = strategy.calculateScore(provider, required);

    assertThat(score).isGreaterThan(0.0);
    assertThat(score).isLessThan(0.5);
  }

  @Test
  @DisplayName("Score ist auf [0.0, 1.0] begrenzt")
  void scoreClampedToRange() {
    var provider = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setSkills(
        List.of(
          "Java",
          "Spring",
          "AWS",
          "K8s",
          "Docker",
          "Python",
          "Go",
          "Rust"
        )
      )
      .setYearsOfExperience(30)
      .setTeamSize(100);
    var required = List.of("Java");

    double score = strategy.calculateScore(provider, required);

    assertThat(score).isBetween(0.0, 1.0);
  }
}
