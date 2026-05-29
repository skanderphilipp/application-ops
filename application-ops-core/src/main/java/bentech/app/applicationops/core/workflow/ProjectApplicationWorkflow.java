// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.workflow;

import java.util.List;
import java.util.Map;

/**
 * Definiert den Standard-Workflow "project_application_v1".
 *
 * Flow:
 *   START → EXTRACT_REQUIREMENTS → MATCH_PROVIDERS → GENERATE_POSITIONING
 *         → DRAFT_ARTIFACTS → REVIEW_GATE → SUBMIT_APPLICATION
 *         → SEND_FOLLOWUP → RECORD_OUTCOME → END
 */
public final class ProjectApplicationWorkflow {

    private ProjectApplicationWorkflow() {}

    public static WorkflowDefinition definition() {
        return new WorkflowDefinition(
            "project_application_v1",
            "Standard-Prozess: ProjectOffer → Case → Match → Artifact → Review → Submit",
            List.of(
                step("START", "Start", WorkflowDefinition.StepType.START, Map.of()),
                step("EXTRACT_REQUIREMENTS", "Anforderungen extrahieren", WorkflowDefinition.StepType.AI_TASK,
                    Map.of("promptKey", "extract_requirements_v1")),
                step("MATCH_PROVIDERS", "ProviderProfile-Matching", WorkflowDefinition.StepType.TOOL_CALL,
                    Map.of("tool", "match_providers", "minScore", 0.3)),
                step("GENERATE_POSITIONING", "Positionierung generieren", WorkflowDefinition.StepType.AI_TASK,
                    Map.of("promptKey", "generate_positioning_v1")),
                step("DRAFT_ARTIFACTS", "Artefakte erstellen", WorkflowDefinition.StepType.TOOL_CALL,
                    Map.of("tool", "create_artifact", "artifactTypes", List.of("CV", "MOTIVATION_LETTER"))),
                step("REVIEW_GATE", "Human Review", WorkflowDefinition.StepType.APPROVAL,
                    Map.of("requiredRole", "reviewer")),
                step("SUBMIT_APPLICATION", "Bewerbung einreichen", WorkflowDefinition.StepType.TOOL_CALL,
                    Map.of("tool", "submit_case")),
                step("SEND_FOLLOWUP", "Follow-up senden", WorkflowDefinition.StepType.TOOL_CALL,
                    Map.of("tool", "draft_email", "emailType", "SUBMISSION")),
                step("RECORD_OUTCOME", "Ergebnis erfassen", WorkflowDefinition.StepType.ASK_USER,
                    Map.of("question", "Wurde das Projekt gewonnen?")),
                step("END", "Ende", WorkflowDefinition.StepType.END, Map.of())
            ),
            List.of(
                trans("START", "EXTRACT_REQUIREMENTS", null, null),
                trans("EXTRACT_REQUIREMENTS", "MATCH_PROVIDERS", "requirementsComplete", "CONDITION"),
                trans("MATCH_PROVIDERS", "GENERATE_POSITIONING", "hasMatchableProvider", "CONDITION"),
                trans("GENERATE_POSITIONING", "DRAFT_ARTIFACTS", null, null),
                trans("DRAFT_ARTIFACTS", "REVIEW_GATE", "artifactsReady", "CONDITION"),
                trans("REVIEW_GATE", "SUBMIT_APPLICATION", "reviewApproved", "APPROVAL"),
                trans("REVIEW_GATE", "DRAFT_ARTIFACTS", null, null), // Changes requested → re-draft
                trans("SUBMIT_APPLICATION", "SEND_FOLLOWUP", "submissionSuccessful", "TOOL_CALL"),
                trans("SEND_FOLLOWUP", "RECORD_OUTCOME", null, null),
                trans("RECORD_OUTCOME", "END", null, null)
            )
        );
    }

    private static WorkflowDefinition.WorkflowStep step(String id, String name,
                                                         WorkflowDefinition.StepType type,
                                                         Map<String, Object> config) {
        return new WorkflowDefinition.WorkflowStep(id, name, type, config);
    }

    private static WorkflowDefinition.WorkflowTransition trans(String from, String to,
                                                                String gate, String gateType) {
        return new WorkflowDefinition.WorkflowTransition(from, to, gate, gateType);
    }
}
