// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferOrigin;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import bentech.app.applicationops.core.service.ProjectOfferService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("ProjectOfferController")
class ProjectOfferControllerTest {

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  private static final UUID OFFER_ID = UUID.randomUUID();
  private ProjectOffer storedOffer;

  @BeforeEach
  void setUp() {
    storedOffer = new ProjectOffer()
      .setId(OFFER_ID)
      .setTitle("Senior Java Developer")
      .setDescription("Building microservices with Spring Boot")
      .setOrigin(OfferOrigin.INBOUND)
      .setStatus(OfferStatus.NEW);

    var testService = new ProjectOfferService(null, null, null) {
      @Override
      public ProjectOffer create(ProjectOffer offer) {
        return storedOffer;
      }

      @Override
      public Optional<ProjectOffer> findById(UUID id) {
        return id.equals(OFFER_ID)
          ? Optional.of(storedOffer)
          : Optional.empty();
      }

      @Override
      public List<ProjectOffer> findAll() {
        return List.of(storedOffer);
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(
      new ProjectOfferController(testService, null)
    )
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Nested
  @DisplayName("POST /api/v1/offers")
  class Create {

    @Test
    @DisplayName("creates a project offer")
    void createOffer() throws Exception {
      Map<String, Object> body = Map.of(
        "title",
        "Senior Java Developer",
        "description",
        "Building microservices with Spring Boot"
      );

      mockMvc
        .perform(
          post("/api/v1/offers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(OFFER_ID.toString()))
        .andExpect(jsonPath("$.title").value("Senior Java Developer"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/offers/{id}")
  class GetById {

    @Test
    @DisplayName("returns 200 when offer found")
    void found() throws Exception {
      mockMvc
        .perform(get("/api/v1/offers/{id}", OFFER_ID))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(OFFER_ID.toString()))
        .andExpect(jsonPath("$.title").value("Senior Java Developer"));
    }

    @Test
    @DisplayName("returns 404 when offer not found")
    void notFound() throws Exception {
      mockMvc
        .perform(
          get(
            "/api/v1/offers/{id}",
            UUID.fromString("00000000-0000-0000-0000-000000000000")
          )
        )
        .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET with malformed UUID returns 400")
    void malformedUuidReturns400() throws Exception {
      mockMvc
        .perform(get("/api/v1/offers/not-a-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_UUID"));
    }
  }

  @Nested
  @DisplayName("GET /api/v1/offers")
  class ListAll {

    @Test
    @DisplayName("lists all offers")
    void listAll() throws Exception {
      mockMvc
        .perform(get("/api/v1/offers"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].title").value("Senior Java Developer"));
    }
  }
}
