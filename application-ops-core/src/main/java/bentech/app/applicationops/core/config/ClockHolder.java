// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.config;

import java.time.Clock;
import java.time.Instant;

/**
 * Thread-safe static clock holder for JPA entity lifecycle callbacks,
 * which cannot use Spring constructor injection.
 *
 * <p>Set once at application startup via {@link ClockConfig}.
 * All entity {@code @PrePersist} / {@code @PreUpdate} methods use
 * {@link #now()} instead of {@code Instant.now()}.
 *
 */
public final class ClockHolder {

  private static volatile Clock clock = Clock.systemUTC();

  private ClockHolder() {
    // utility class
  }

  /** Returns the current instant using the configured clock. */
  public static Instant now() {
    return Instant.now(clock);
  }

  /** Returns the configured clock (for direct use in services). */
  public static Clock getClock() {
    return clock;
  }

  /**
   * Called by {@link ClockConfig} at startup to replace the default
   * system clock with the Spring-managed bean.
   */
  static void setClock(Clock c) {
    clock = c;
  }
}
