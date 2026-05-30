// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("HealthController")
class HealthControllerTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    Clock fixedClock = Clock.fixed(
      Instant.parse("2026-06-02T10:00:00Z"),
      ZoneId.of("UTC")
    );

    mockMvc = MockMvcBuilders.standaloneSetup(new HealthController(fixedClock))
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Test
  @DisplayName("GET /api/health returns UP status with timestamp")
  void healthEndpointReturnsUp() throws Exception {
    mockMvc
      .perform(get("/api/health"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.status").value("UP"))
      .andExpect(jsonPath("$.service").value("application-ops"))
      .andExpect(jsonPath("$.version").value("0.0.1-SNAPSHOT"))
      .andExpect(jsonPath("$.timestamp").value("2026-06-02T10:00:00Z"));
  }
}
