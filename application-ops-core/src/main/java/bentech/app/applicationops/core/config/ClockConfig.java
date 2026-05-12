// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides a {@link Clock} bean for the entire application.
 * Entities use {@link ClockHolder} (static bridge for JPA callbacks);
 * services and controllers inject {@code Clock} directly.
 *
 */
@Configuration
public class ClockConfig {

  @Bean
  public Clock clock() {
    Clock clock = Clock.systemUTC();
    ClockHolder.setClock(clock);
    return clock;
  }
}
