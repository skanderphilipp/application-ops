// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

/**
 * AI Client abstraction — provider-agnostic via Spring AI.
 * Currently backed by Mistral, swappable to any OpenAI-compatible provider.
 */
public interface AiClient {
  String complete(String promptKey, String promptText);

  default String complete(String promptKey, String promptText, int maxTokens) {
    return complete(promptKey, promptText);
  }

  double totalCost();
  long totalPromptTokens();
  long totalCompletionTokens();
  long totalCalls();
}
