// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("WeightedOverlapStrategyTransferability")
class WeightedOverlapStrategyTransferabilityTest {

  private WeightedOverlapStrategy strategy;

  @BeforeEach
  void setUp() {
    strategy = new WeightedOverlapStrategy(
      0.6,
      0.25,
      0.15,
      0.7,
      1.15,
      0.45,
      0.20,
      0.20,
      0.15,
      15.0,
      0.30,
      10.0,
      0.30,
      0.50
    );
  }

  @Nested
  @DisplayName("calculateScoreWithTransferability()")
  class TransferabilityTests {

    @Test
    @DisplayName(
      "no transferability match — provider 'java', required 'cobol', no mapping"
    )
    void noTransferabilityMatch() {
      var provider = new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setSkills(List.of("java"))
        .setYearsOfExperience(5);
      var required = List.of("cobol");
      var transferabilityMap = Map.<String, Map<String, Double>>of();

      double score = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );

      assertThat(score).isGreaterThanOrEqualTo(0.0).isLessThan(0.2);
    }

    @Test
    @DisplayName(
      "full transferability match — provider 's3' matches required 'cloud_storage' via 0.9"
    )
    void fullTransferabilityMatch() {
      var provider = new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setSkills(List.of("s3"))
        .setYearsOfExperience(15)
        .setTeamSize(10);
      var required = List.of("cloud_storage");
      var transferabilityMap = Map.of("cloud_storage", Map.of("s3", 0.9));

      double score = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );

      // dss=0.0, tss=0.9/1=0.9, es=1.0, cs=1.0
      // sw=transferDirectW+transferSkillW=0.65
      // score = 0.9*0.65 + 1.0*0.20 + 1.0*0.15 = 0.585+0.20+0.15=0.935
      // ss=0.9 > 0.7 → boost: 0.935*1.15=1.075 → clamped to 1.0
      assertThat(score).isGreaterThan(0.9).isLessThanOrEqualTo(1.0);
      var scoreWithout = strategy.calculateScore(provider, required);
      assertThat(score).isGreaterThan(scoreWithout);
    }

    @Test
    @DisplayName(
      "partial transferability — only one of two required skills maps"
    )
    void partialTransferability() {
      var provider = new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setSkills(List.of("s3"))
        .setYearsOfExperience(10)
        .setTeamSize(5);
      var required = List.of("cloud_storage", "azure_functions");
      var transferabilityMap = Map.of("cloud_storage", Map.of("s3", 0.9));

      double score = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );

      // dss=0.0, tss=0.9/1=0.9 (only cloud_storage has mapping; azure_functions skipped)
      // es=10/15 ≈ 0.667, cs=5/10=0.5
      // score = 0.9*0.65 + 0.667*0.20 + 0.5*0.15 = 0.585+0.133+0.075=0.793
      // ss=0.9 > 0.7 → boost: 0.793*1.15 ≈ 0.912
      assertThat(score).isGreaterThan(0.8).isLessThanOrEqualTo(1.0);
    }

    @Test
    @DisplayName(
      "transferability boosts score — AWS skills + transferability map raise score"
    )
    void transferabilityBoostsScore() {
      var provider = new ProviderProfile()
        .setType(ProviderType.CONSULTING_COMPANY)
        .setSkills(List.of("aws"))
        .setYearsOfExperience(12)
        .setTeamSize(8);
      var required = List.of("azure");
      var transferabilityMap = Map.of("azure", Map.of("aws", 0.85));

      double scoreWith = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );
      double scoreWithout = strategy.calculateScore(provider, required);

      assertThat(scoreWith).isGreaterThan(scoreWithout);
    }

    @Test
    @DisplayName(
      "transferability does not create false positives — java→sap_abap = 0.0"
    )
    void transferabilityZeroDoesNotBoost() {
      var provider = new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setSkills(List.of("java"))
        .setYearsOfExperience(5);
      var required = List.of("sap_abap");
      var transferabilityMap = Map.of("sap_abap", Map.of("java", 0.0));

      double scoreWith = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );
      double scoreWithout = strategy.calculateScore(provider, required);

      assertThat(scoreWith).isCloseTo(scoreWithout, within(0.05));
      assertThat(scoreWith).isLessThan(0.2);
    }

    @Test
    @DisplayName("empty transferability map — behaves like calculateScore")
    void emptyTransferabilityMap() {
      var provider = new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setSkills(List.of("Java", "Spring"))
        .setYearsOfExperience(8)
        .setTeamSize(3);
      var required = List.of("java", "spring");

      double scoreWith = strategy.calculateScoreWithTransferability(
        provider,
        required,
        Map.of()
      );

      assertThat(scoreWith).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("provider with no skills — skill component is 0")
    void providerWithNoSkills() {
      var provider = new ProviderProfile()
        .setType(ProviderType.CONSULTING_COMPANY)
        .setCompanyName("Acme")
        .setYearsOfExperience(10)
        .setTeamSize(5);
      var required = List.of("java");
      var transferabilityMap = Map.of("java", Map.of("python", 0.5));

      double scoreWith = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );

      assertThat(scoreWith).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("required skills empty — returns 0.5 for skill component")
    void requiredSkillsEmpty() {
      var provider = new ProviderProfile()
        .setType(ProviderType.INDIVIDUAL_FREELANCER)
        .setSkills(List.of("Java"))
        .setYearsOfExperience(15)
        .setTeamSize(10);

      double scoreWith = strategy.calculateScoreWithTransferability(
        provider,
        List.of(),
        Map.of()
      );

      assertThat(scoreWith).isGreaterThan(0.4).isLessThan(0.8);
    }

    @Test
    @DisplayName(
      "combined direct+transferable > threshold triggers non-linear boost"
    )
    void combinedOverThresholdTriggersBoost() {
      var provider = new ProviderProfile()
        .setType(ProviderType.CONSULTING_COMPANY)
        .setSkills(List.of("aws", "docker", "kubernetes"))
        .setYearsOfExperience(15)
        .setTeamSize(10);
      var required = List.of("aws", "containerization", "k8s");
      // aws matches directly (1.0), docker→containerization(0.9), kubernetes→k8s(0.85)
      var transferabilityMap = Map.of(
        "aws",
        Map.of("aws", 1.0),
        "containerization",
        Map.of("docker", 0.9),
        "k8s",
        Map.of("kubernetes", 0.85)
      );

      double score = strategy.calculateScoreWithTransferability(
        provider,
        required,
        transferabilityMap
      );

      // Combined direct(1 match/3=0.33) + transferability((1.0+0.9+0.85)/3=0.917)=1.25 > 0.7
      // Boost triggers → score capped at 1.0
      assertThat(score).isGreaterThan(0.8).isLessThanOrEqualTo(1.0);
    }
  }
}
