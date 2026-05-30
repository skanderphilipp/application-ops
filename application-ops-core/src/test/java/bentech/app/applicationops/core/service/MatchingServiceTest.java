// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.ai.EmbeddingService;
import bentech.app.applicationops.core.ai.SkillOntologyMapping;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.repository.MatchResultRepository;
import bentech.app.applicationops.core.repository.MatchRunRepository;
import bentech.app.applicationops.core.repository.ProviderProfileRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

  @Mock
  ProviderProfileRepository providerRepo;

  @Mock
  MatchRunRepository matchRunRepo;

  @Mock
  MatchResultRepository matchResultRepo;

  @Mock
  EmbeddingService embeddingService;

  @Mock
  StrategyRegistry strategyRegistry;

  private MatchingService service;

  @BeforeEach
  void setUp() {
    var pipeline = new MatchPipeline(
      providerRepo,
      matchRunRepo,
      matchResultRepo,
      embeddingService,
      strategyRegistry,
      null,
      null // MockingService not available in unit test
    );
    service = new MatchingService(
      pipeline,
      providerRepo,
      matchRunRepo,
      matchResultRepo,
      embeddingService,
      strategyRegistry,
      null,
      null
    );
    when(embeddingService.embed(anyString())).thenReturn(new float[1536]);
    when(embeddingService.toPgVector(any())).thenReturn("[0.0]");
    when(matchRunRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(strategyRegistry.forDomain(any())).thenReturn(
      new SkillOverlapStrategy()
    );
  }

  @Test
  @DisplayName("Exakter Skill-Match via pgvector + Ontologie-Normalisierung")
  void exactSkillMatch() {
    var provider = new ProviderProfile()
      .setId(UUID.randomUUID())
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Skander")
      .setSkills(List.of("Java", "Spring Boot", "AWS", "AI/LLM"))
      .setYearsOfExperience(12)
      .setStatus(ProfileStatus.ACTIVE);

    when(providerRepo.findSimilarByEmbedding(anyString(), anyInt())).thenReturn(
      List.of(provider)
    );
    when(matchResultRepo.saveAll(any())).thenReturn(List.of());

    var run = service.match(
      UUID.randomUUID(),
      "test",
      List.of("Java", "Spring Boot"),
      5
    );
    assertThat(run.getReturnedResults()).isGreaterThan(0);
  }

  @Test
  @DisplayName("Kein Skill-Match → 0 Results")
  void noMatch() {
    var provider = new ProviderProfile()
      .setId(UUID.randomUUID())
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Skander")
      .setSkills(List.of("Java"))
      .setStatus(ProfileStatus.ACTIVE);

    when(providerRepo.findSimilarByEmbedding(anyString(), anyInt())).thenReturn(
      List.of(provider)
    );

    var run = service.match(UUID.randomUUID(), "test", List.of("COBOL"), 5);
    assertThat(run.getReturnedResults()).isEqualTo(0);
  }

  @Test
  @DisplayName("Provider ohne Skills → kein Result")
  void providerWithoutSkills() {
    var provider = new ProviderProfile()
      .setId(UUID.randomUUID())
      .setType(ProviderType.CONSULTING_COMPANY)
      .setCompanyName("Test GmbH")
      .setStatus(ProfileStatus.ACTIVE);

    when(providerRepo.findSimilarByEmbedding(anyString(), anyInt())).thenReturn(
      List.of(provider)
    );

    var run = service.match(UUID.randomUUID(), "test", List.of("Java"), 5);
    assertThat(run.getReturnedResults()).isEqualTo(0);
  }

  @Test
  @DisplayName("Partieller Skill-Match via Ontologie-Normalisierung")
  void partialMatch() {
    var provider = new ProviderProfile()
      .setId(UUID.randomUUID())
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Skander")
      .setSkills(List.of("Java", "Spring Boot"))
      .setYearsOfExperience(8)
      .setStatus(ProfileStatus.ACTIVE);

    when(providerRepo.findSimilarByEmbedding(anyString(), anyInt())).thenReturn(
      List.of(provider)
    );
    when(matchResultRepo.saveAll(any())).thenAnswer(i -> i.getArgument(0));

    var run = service.match(
      UUID.randomUUID(),
      "test",
      List.of("Java", "Spring Boot", "AI/LLM"),
      5
    );
    assertThat(run.getReturnedResults()).isEqualTo(1);
  }
}
