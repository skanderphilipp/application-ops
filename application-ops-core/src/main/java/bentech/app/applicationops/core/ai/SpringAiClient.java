// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Spring AI implementation of {@link AiClient}.
 * Uses Spring AI's {@link ChatModel} abstraction — provider-agnostic,
 * configured via {@code spring.ai.openai.*} properties.
 *
 * <p>Works with Mistral (via OpenAI-compatible API), OpenAI, Azure OpenAI,
 * or any provider supporting the OpenAI chat completions protocol.
 */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnBean(ChatModel.class)
public class SpringAiClient implements AiClient {

  private static final Logger log = LoggerFactory.getLogger(SpringAiClient.class);
  private final ChatModel chatModel;
  private final String model;
  private final double costPerMInput;
  private final double costPerMOutput;

  private final AtomicLong totalPromptTokens = new AtomicLong(0);
  private final AtomicLong totalCompletionTokens = new AtomicLong(0);
  private final AtomicLong totalCalls = new AtomicLong(0);

  public SpringAiClient(
      ChatModel chatModel,
      @Value("${spring.ai.openai.chat.options.model:mistral-small-latest}") String model) {
    this.chatModel = chatModel;
    this.model = model;
    this.costPerMInput = inputCost(model);
    this.costPerMOutput = outputCost(model);
    log.info("SpringAiClient: model={}, ${}/M in, ${}/M out", model, costPerMInput, costPerMOutput);
  }

  @Override
  public String complete(String promptKey, String promptText) {
    long callNum = totalCalls.incrementAndGet();
    log.debug("LLM #{}: promptKey={}, chars={}", callNum, promptKey, promptText.length());
    try {
      ChatResponse response = chatModel.call(new Prompt(promptText));
      String content = response.getResult().getOutput().getText();
      content = content != null ? content.strip() : "";

      var usage = response.getMetadata().getUsage();
      if (usage != null) {
        long in = usage.getPromptTokens();
        long out = usage.getCompletionTokens();
        totalPromptTokens.addAndGet(in);
        totalCompletionTokens.addAndGet(out);

        double cost = (in / 1_000_000.0) * costPerMInput
            + (out / 1_000_000.0) * costPerMOutput;
        log.info("LLM #{}: {} | in={} out={} cost=${}",
            callNum, promptKey, in, out, String.format("%.6f", cost));
      }
      return content;
    } catch (Exception e) {
      log.error("LLM #{} failed: {}", callNum, promptKey, e);
      throw new AiCallException("LLM call failed: " + promptKey, e);
    }
  }

  @Override
  public double totalCost() {
    return (totalPromptTokens.get() / 1_000_000.0) * costPerMInput
        + (totalCompletionTokens.get() / 1_000_000.0) * costPerMOutput;
  }

  @Override
  public long totalPromptTokens() {
    return totalPromptTokens.get();
  }

  @Override
  public long totalCompletionTokens() {
    return totalCompletionTokens.get();
  }

  @Override
  public long totalCalls() {
    return totalCalls.get();
  }

  public void resetCounters() {
    totalPromptTokens.set(0);
    totalCompletionTokens.set(0);
    totalCalls.set(0);
  }

  private static double inputCost(String model) {
    return model.contains("large") ? 2.00
        : model.contains("nemo") ? 0.15
        : model.contains("8b") ? 0.10
        : 0.20;
  }

  private static double outputCost(String model) {
    return model.contains("large") ? 6.00
        : model.contains("nemo") ? 0.15
        : model.contains("8b") ? 0.10
        : 0.60;
  }

  public static class AiCallException extends RuntimeException {
    public AiCallException(String msg, Throwable cause) {
      super(msg, cause);
    }
  }
}
