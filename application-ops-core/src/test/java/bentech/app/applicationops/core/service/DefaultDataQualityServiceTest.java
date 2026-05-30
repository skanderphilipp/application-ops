// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.*;

@DisplayName("DefaultDataQualityService")
class DefaultDataQualityServiceTest {

  private DefaultDataQualityService service;

  @BeforeEach
  void setUp() {
    service = new DefaultDataQualityService();
  }

  // ─── Provider Quality ──────────────────────────────────

  @Test
  @DisplayName("Provider — vollständiges Profil (person)")
  void providerComplete() {
    var profile = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Jane Doe")
      .setSkills(List.of("Java", "Spring Boot", "Kubernetes"))
      .setSummary(
        "Experienced backend developer with over 10 years building scalable systems"
      )
      .setYearsOfExperience(10)
      .setCurrentRole("Senior Developer")
      .setSeniority("SENIOR")
      .setMetadata("{\"contact\":{\"email\":\"jane@example.com\",\"phone\":\"+49\",\"location\":\"Berlin\"}}");

    var result = service.assess(profile);

    assertThat(result.isComplete()).isTrue();
    assertThat(result.score()).isEqualTo(100);
    assertThat(result.gaps()).isEmpty();
  }

  @Test
  @DisplayName("Provider — unvollständig (keine Skills, kurze Summary)")
  void providerIncomplete() {
    var profile = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("John")
      .setSkills(List.of("Java"))
      .setSummary("short")
      .setMetadata("{}");

    var result = service.assess(profile);

    assertThat(result.isComplete()).isFalse();
    assertThat(result.score()).isLessThan(100);
    assertThat(result.gaps()).isNotEmpty();
    assertThat(result.gaps()).extracting(DataQualityResult.Gap::field)
      .contains("skills", "summary", "contact.email");
  }

  @Test
  @DisplayName("Provider — company missing company name")
  void providerCompanyMissingName() {
    var profile = new ProviderProfile()
      .setType(ProviderType.CONSULTING_COMPANY)
      .setSkills(List.of("Java", "Spring Boot", "AWS"))
      .setSummary(
        "A consulting company specializing in enterprise Java development"
      );

    var result = service.assess(profile);

    assertThat(result.gaps()).extracting(DataQualityResult.Gap::field)
      .contains("companyName");
  }

  @Test
  @DisplayName("Provider — company with companyName passes person check")
  void providerCompanyComplete() {
    var profile = new ProviderProfile()
      .setType(ProviderType.CONSULTING_COMPANY)
      .setCompanyName("Acme Solutions GmbH")
      .setSkills(List.of("Java", "Spring Boot", "AWS", "Kubernetes"))
      .setSummary(
        "A consulting company specializing in cloud-native enterprise Java development and deployment."
      )
      .setMetadata("{\"contact\":{\"email\":\"info@acme.com\"}}");

    var result = service.assess(profile);

    assertThat(result.isComplete()).isTrue();
    assertThat(result.gaps()).noneMatch(g -> "companyName".equals(g.field()));
  }

  // ─── Offer Quality ─────────────────────────────────────

  @Test
  @DisplayName("Offer — vollständig")
  void offerComplete() {
    var offer = new ProjectOffer()
      .setTitle("Backend Engineer")
      .setDescription(
        "We are looking for an experienced backend engineer to join our team and build scalable microservices using Java and Spring Boot."
      )
      .setRequirements("{\"requiredSkills\": [\"Java\", \"Spring Boot\"]}")
      .setDeadline(Instant.parse("2025-12-31T00:00:00Z"));

    var result = service.assess(offer);

    assertThat(result.isComplete()).isTrue();
    assertThat(result.score()).isEqualTo(100);
    assertThat(result.gaps()).isEmpty();
  }

  @Test
  @DisplayName("Offer — unvollständig (kein Titel, kurze Description)")
  void offerIncomplete() {
    var offer = new ProjectOffer()
      .setTitle("")
      .setDescription("short");

    var result = service.assess(offer);

    assertThat(result.isComplete()).isFalse();
    assertThat(result.score()).isLessThan(100);
    assertThat(result.gaps()).isNotEmpty();
    assertThat(result.gaps()).extracting(DataQualityResult.Gap::field)
      .contains("title", "description");
  }
}
