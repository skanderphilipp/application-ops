// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferOrigin;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import bentech.app.applicationops.core.service.ProjectOfferService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("IngestionController")
class IngestionControllerTest {

  private MockMvc mockMvc;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    var counter = new AtomicInteger(0);
    Clock fixedClock = Clock.fixed(
      Instant.parse("2026-06-02T10:00:00Z"),
      ZoneId.of("UTC")
    );

    var offerId1 = UUID.randomUUID();
    var offerId2 = UUID.randomUUID();

    var testService = new ProjectOfferService(null, null, null) {
      @Override
      public ProjectOffer create(ProjectOffer offer) {
        int c = counter.incrementAndGet();
        return new ProjectOffer()
          .setId(c == 1 ? offerId1 : offerId2)
          .setTitle(offer.getTitle())
          .setOrigin(OfferOrigin.valueOf("PLATFORM"))
          .setStatus(OfferStatus.NEW);
      }
    };

    mockMvc = MockMvcBuilders.standaloneSetup(
      new IngestionController(testService, fixedClock)
    )
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Nested
  @DisplayName("POST /api/v1/ingestion/offers")
  class IngestOffers {

    @Test
    @DisplayName("successfully ingests offers and returns imported IDs")
    void successfulIngestion() throws Exception {
      Map<String, Object> body = Map.of(
        "source",
        "PLATFORM",
        "offers",
        List.of(
          Map.of(
            "title",
            "Senior Java Dev",
            "description",
            "Spring Boot backend role",
            "sourceUrl",
            "https://jobs.example.com/1"
          ),
          Map.of(
            "title",
            "DevOps Engineer",
            "description",
            "Kubernetes and CI/CD",
            "sourceUrl",
            "https://jobs.example.com/2"
          )
        )
      );

      mockMvc
        .perform(
          post("/api/v1/ingestion/offers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imported").value(2))
        .andExpect(jsonPath("$.errors.length()").value(0))
        .andExpect(jsonPath("$.importedIds.length()").value(2));
    }

    @Test
    @DisplayName("returns 400 when offers array is empty")
    void emptyOffersReturns400() throws Exception {
      Map<String, Object> body = Map.of("offers", List.of());

      mockMvc
        .perform(
          post("/api/v1/ingestion/offers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("No offers provided"));
    }

    @Test
    @DisplayName("returns 400 when offers field is missing")
    void missingOffersFieldReturns400() throws Exception {
      Map<String, Object> body = Map.of("source", "PLATFORM");

      mockMvc
        .perform(
          post("/api/v1/ingestion/offers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("No offers provided"));
    }

    @Test
    @DisplayName("reports errors for offers with missing titles")
    void missingTitleReturnsError() throws Exception {
      Map<String, Object> body = Map.of(
        "source",
        "PLATFORM",
        "offers",
        List.of(
          Map.of("title", "Valid Offer", "description", "A real job"),
          Map.of("description", "No title here")
        )
      );

      mockMvc
        .perform(
          post("/api/v1/ingestion/offers")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imported").value(1))
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0].reason").value("MISSING_TITLE"))
        .andExpect(jsonPath("$.errors[0].raw").exists());
    }
  }
}
