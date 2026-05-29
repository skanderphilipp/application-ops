// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.workflow;

import java.util.List;
import java.util.Map;

/**
 * Definiert einen Workflow-Graphen: Steps, Transitionen und Condition Gates.
 * Jeder Workflow (project_application_v1, proposal_v1, outreach_v1)
 * wird als WorkflowDefinition deklariert.
 */
public record WorkflowDefinition(
    String key,
    String description,
    List<WorkflowStep> steps,
    List<WorkflowTransition> transitions
) {

    public record WorkflowStep(
        String id,
        String name,
        StepType type,        // AI_TASK, TOOL_CALL, APPROVAL, CONDITION, START, END
        Map<String, Object> config
    ) {}

    public record WorkflowTransition(
        String from,
        String to,
        String gate,          // null =无条件, sonst Gate-Name
        String gateType       // CONDITION, APPROVAL, TOOL_CALL
    ) {}

    public enum StepType {
        START, END, AI_TASK, TOOL_CALL, APPROVAL, CONDITION, ASK_USER
    }
}
