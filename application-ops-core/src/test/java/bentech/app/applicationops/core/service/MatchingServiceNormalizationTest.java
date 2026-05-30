// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.ai.AiClient;
import bentech.app.applicationops.core.ai.SkillNormalizationService;
import bentech.app.applicationops.core.ai.SkillOntologyMapping;
import bentech.app.applicationops.core.domain.MatchResult;
import bentech.app.applicationops.core.domain.MatchRun;
import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.repository.MatchResultRepository;
import bentech.app.applicationops.core.repository.MatchRunRepository;
import bentech.app.applicationops.core.repository.ProviderProfileRepository;
import bentech.app.applicationops.core.repository.SkillConceptRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@DisplayName("MatchingServiceNormalization")
@ExtendWith(MockitoExtension.class)
class MatchingServiceNormalizationTest {

  @Mock
  private ProviderProfileRepository providerRepo;

  @Mock
  private MatchRunRepository matchRunRepo;

  @Mock
  private MatchResultRepository matchResultRepo;

  @Mock
  private AiClient aiClient;

  @Mock
  private SkillConceptRepository normalizationRepo;

  private StrategyRegistry strategyRegistry;
  private SkillOntologyMapping fallbackOntology;
  private SkillNormalizationService normalizationService;

  private static final UUID OFFER_ID = UUID.randomUUID();
  private static final UUID PROVIDER_ID = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    strategyRegistry = new StrategyRegistry();
    strategyRegistry.setMinScoreThreshold(0.3);
    strategyRegistry.setDefaultResultLimit(5);

    fallbackOntology = new SkillOntologyMapping(null);
    normalizationService = new SkillNormalizationService(
      normalizationRepo,
      aiClient,
      fallbackOntology
    );
  }

  private String observabilityJson() {
    return """
    {"canonical_concept":"observability","aliases":["monitoring"],\
    "related_skills":["prometheus","grafana","opentelemetry"],\
    "transferable_to":[],"transferability_scores":[]}\
    """;
  }

  private String prometheusJson() {
    return """
    {"canonical_concept":"monitoring","aliases":[],\
    "related_skills":["grafana","alertmanager"],\
    "transferable_to":[],"transferability_scores":[]}""";
  }

  private ProviderProfile buildProvider() {
    return new ProviderProfile()
      .setId(PROVIDER_ID)
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Jane Monitor")
      .setSkills(List.of("prometheus"))
      .setSummary("Observability expert")
      .setStatus(ProfileStatus.ACTIVE)
      .setYearsOfExperience(10)
      .setTeamSize(3);
  }

  private void stubPipelineMocks() {
    when(providerRepo.findAll()).thenReturn(List.of(buildProvider()));
    when(matchRunRepo.save(any(MatchRun.class))).thenAnswer(inv ->
      inv.getArgument(0)
    );
    when(matchResultRepo.saveAll(any())).thenReturn(List.of());
  }

  private void stubNormalizationCacheMisses() {
    when(
      normalizationRepo.findBySkillNameIgnoreCase("observability")
    ).thenReturn(Optional.empty());
    when(normalizationRepo.findBySkillNameIgnoreCase("prometheus")).thenReturn(
      Optional.empty()
    );
    when(
      aiClient.complete(eq("normalize_skill_v1"), contains("observability"))
    ).thenReturn(observabilityJson());
    when(
      aiClient.complete(eq("normalize_skill_v1"), contains("prometheus"))
    ).thenReturn(prometheusJson());
  }

  private MatchingService createServiceWithNormalization() {
    var pipeline = new MatchPipeline(
      providerRepo,
      matchRunRepo,
      matchResultRepo,
      null,
      strategyRegistry,
      normalizationService,
      null // MatchingService injected lazily, null for unit test
    );
    var svc = new MatchingService(
      pipeline,
      providerRepo,
      matchRunRepo,
      matchResultRepo,
      null,
      strategyRegistry,
      null,
      normalizationService
    );
    // Wire back-reference for buildResult calls
    // (circular ref resolved via @Lazy in production, manual here)
    return svc;
  }

  private MatchingService createServiceWithoutNormalization() {
    var pipeline = new MatchPipeline(
      providerRepo,
      matchRunRepo,
      matchResultRepo,
      null,
      strategyRegistry,
      null,
      null
    );
    var svc = new MatchingService(
      pipeline,
      providerRepo,
      matchRunRepo,
      matchResultRepo,
      null,
      strategyRegistry,
      null,
      null
    );
    return svc;
  }

  @Test
  @DisplayName(
    "matchOfferFullSweep uses SkillNormalizationService — prometheus matches observability"
  )
  void matchOfferFullSweepUsesNormalization() {
    stubPipelineMocks();
    stubNormalizationCacheMisses();
    var svc = createServiceWithNormalization();

    var run = svc.matchOfferFullSweep(
      OFFER_ID,
      "Observability platform",
      List.of("observability"),
      10
    );

    assertThat(run.getReturnedResults()).isEqualTo(1);
    verify(matchResultRepo).saveAll(
      argThat(results -> {
        int count = 0;
        for (var ignored : results) count++;
        return count == 1;
      })
    );
  }

  @Test
  @DisplayName(
    "matchOfferFullSweep without normalizationService — prometheus does NOT match observability"
  )
  void matchOfferWithoutNormalization() {
    stubPipelineMocks();
    var svc = createServiceWithoutNormalization();

    var run = svc.matchOfferFullSweep(
      OFFER_ID,
      "Observability platform",
      List.of("observability"),
      10
    );

    assertThat(run.getReturnedResults()).isEqualTo(0);
  }

  @Test
  @DisplayName("matchOffer uses SkillNormalizationService when available")
  void matchOfferPipelineUsesNormalization() {
    stubPipelineMocks();
    stubNormalizationCacheMisses();
    var svc = createServiceWithNormalization();

    var run = svc.matchOffer(
      OFFER_ID,
      "Observability platform",
      List.of("observability"),
      10
    );

    assertThat(run.getReturnedResults()).isEqualTo(1);
  }

  @Test
  @DisplayName(
    "match (case-scoped) uses SkillNormalizationService when available"
  )
  void matchPipelineUsesNormalization() {
    var caseId = UUID.randomUUID();
    stubPipelineMocks();
    stubNormalizationCacheMisses();
    var svc = createServiceWithNormalization();

    var run = svc.match(
      caseId,
      "Observability platform",
      List.of("observability"),
      10
    );

    assertThat(run.getReturnedResults()).isEqualTo(1);
    assertThat(run.getCaseId()).isEqualTo(caseId);
  }
}
