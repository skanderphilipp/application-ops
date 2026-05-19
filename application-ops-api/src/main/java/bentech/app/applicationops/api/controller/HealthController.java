// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.controller;

/**
 * Health check endpoint returning service status, version, and current timestamp.
 * <p>
 */

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

  private final Clock clock;

  public HealthController(Clock clock) {
    this.clock = clock;
  }

  @GetMapping("/api/health")
  public Map<String, Object> health() {
    return Map.of(
      "status",
      "UP",
      "service",
      "application-ops",
      "version",
      "0.0.1-SNAPSHOT",
      "timestamp",
      Instant.now(clock).toString()
    );
  }
}
