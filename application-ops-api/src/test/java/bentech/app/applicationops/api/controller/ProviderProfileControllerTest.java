// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.service.ProviderProfileService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("ProviderProfileController")
class ProviderProfileControllerTest {

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  private static final UUID PROFILE_ID = UUID.randomUUID();
  private ProviderProfile storedProfile;

  private static ProviderProfile buildProfile() {
    return new ProviderProfile()
      .setId(PROFILE_ID)
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Jane Doe")
      .setSkills(List.of("Java", "Spring"))
      .setSummary("Experienced backend developer")
      .setStatus(ProfileStatus.ACTIVE);
  }

  @BeforeEach
  void setUp() {
    storedProfile = buildProfile();
    var deactivated = new AtomicInteger(0);

    var testService = new ProviderProfileService(null, null) {
      @Override
      public ProviderProfile create(ProviderProfile profile) {
        return storedProfile;
      }

      @Override
      public Optional<ProviderProfile> findById(UUID id) {
        return id.equals(PROFILE_ID)
          ? Optional.of(storedProfile)
          : Optional.empty();
      }

      @Override
      public List<ProviderProfile> findAll() {
        return List.of(
          storedProfile,
          new ProviderProfile()
            .setId(UUID.randomUUID())
            .setType(ProviderType.AGENCY)
            .setFullName("Acme Corp")
            .setSummary("Agency profile")
            .setStatus(ProfileStatus.ACTIVE)
        );
      }

      @Override
      public List<ProviderProfile> findByType(ProviderType type) {
        return List.of(storedProfile);
      }

      @Override
      public ProviderProfile update(UUID id, ProviderProfile update) {
        return new ProviderProfile()
          .setId(PROFILE_ID)
          .setType(ProviderType.AGENCY)
          .setFullName("Jane Smith")
          .setSummary("Updated summary")
          .setStatus(ProfileStatus.ACTIVE);
      }

      @Override
      public void deactivate(UUID id) {
        deactivated.incrementAndGet();
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(
      new ProviderProfileController(testService, null)
    )
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Nested
  @DisplayName("POST /api/v1/providers")
  class Create {

    @Test
    @DisplayName("creates a provider profile")
    void createProvider() throws Exception {
      Map<String, Object> body = Map.of(
        "type",
        "INDIVIDUAL_FREELANCER",
        "fullName",
        "Jane Doe",
        "skills",
        List.of("Java", "Spring"),
        "summary",
        "Experienced backend developer"
      );

      mockMvc
        .perform(
          post("/api/v1/providers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(PROFILE_ID.toString()))
        .andExpect(jsonPath("$.fullName").value("Jane Doe"))
        .andExpect(jsonPath("$.type").value("INDIVIDUAL_FREELANCER"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/providers/{id}")
  class GetById {

    @Test
    @DisplayName("returns 200 when provider found")
    void found() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/{id}", PROFILE_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(PROFILE_ID.toString()))
        .andExpect(jsonPath("$.fullName").value("Jane Doe"));
    }

    @Test
    @DisplayName("returns 404 when provider not found")
    void notFound() throws Exception {
      mockMvc
        .perform(
          get(
            "/api/v1/providers/{id}",
            UUID.fromString("00000000-0000-0000-0000-000000000000")
          )
        )
        .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers/not-a-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/providers")
  class ListAll {

    @Test
    @DisplayName("lists all providers")
    void listAll() throws Exception {
      mockMvc
        .perform(get("/api/v1/providers"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("filters providers by type")
    void filterByType() throws Exception {
      mockMvc
        .perform(
          get("/api/v1/providers").param("type", "INDIVIDUAL_FREELANCER")
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].type").value("INDIVIDUAL_FREELANCER"));
    }
  }

  @Nested
  @DisplayName("PATCH /api/v1/providers/{id}")
  class Update {

    @Test
    @DisplayName("updates a provider profile")
    void updateProvider() throws Exception {
      Map<String, Object> body = Map.of(
        "fullName",
        "Jane Smith",
        "type",
        "AGENCY",
        "summary",
        "Updated summary"
      );

      mockMvc
        .perform(
          patch("/api/v1/providers/{id}", PROFILE_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fullName").value("Jane Smith"))
        .andExpect(jsonPath("$.type").value("AGENCY"));
    }
  }

  @Nested
  @DisplayName("DELETE /api/v1/providers/{id}")
  class Deactivate {

    @Test
    @DisplayName("deactivates provider and returns 204")
    void deactivate() throws Exception {
      mockMvc
        .perform(delete("/api/v1/providers/{id}", PROFILE_ID))
        .andExpect(status().isNoContent());
    }
  }
}
