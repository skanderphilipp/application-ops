// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.api.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declarative rate limit for REST endpoints.
 *
 * <p>Example:
 * <pre>
 * &#64;RateLimit(capacity = 20, refillPerMinute = 10)
 * &#64;PostMapping
 * public ResponseEntity<?> create(...) { }
 * </pre>
 *
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {
  int capacity() default 100;
  int refillPerMinute() default 60;
  String key() default "";
}
