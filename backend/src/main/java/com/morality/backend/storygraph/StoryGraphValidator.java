package com.morality.backend.storygraph;

import com.morality.backend.story.Choice;
import com.morality.backend.story.Scene;
import com.morality.backend.story.SceneBlock;
import com.morality.backend.story.SceneType;
import com.morality.backend.storygraph.GraphDtos.ValidationIssue;
import com.morality.backend.storygraph.GraphDtos.ValidationResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Read-only readiness checks: drafts can remain incomplete, and cycles are valid graph structures. */
@Component
public class StoryGraphValidator {
    public ValidationResponse validate(UUID experienceId, UUID startSceneId, List<Scene> scenes,
                                       List<SceneBlock> blocks, List<Choice> choices) {
        List<ValidationIssue> issues = new ArrayList<>();
        Set<UUID> ids = new HashSet<>();
        Map<UUID, List<UUID>> edges = new HashMap<>();
        Map<UUID, List<Choice>> choicesByScene = new HashMap<>();
        for (Scene scene : scenes) {
            ids.add(scene.getId());
            edges.put(scene.getId(), new ArrayList<>());
        }
        if (startSceneId == null || !ids.contains(startSceneId)) {
            issue(issues, "INVALID_START_SCENE", null, startSceneId,
                    "Select a start scene belonging to this experience.");
        }
        for (Choice choice : choices) {
            Scene source = choice.getScene();
            choicesByScene.computeIfAbsent(source.getId(), ignored -> new ArrayList<>()).add(choice);
            if (!ids.contains(source.getId()) || source.getType() != SceneType.DECISION) {
                issue(issues, "INVALID_CHOICE_SOURCE", source.getId(), choice.getId(),
                        "Choices may only originate from decision scenes in this experience.");
            }
            Scene destination = choice.getDestinationScene();
            if (destination == null) {
                issue(issues, "MISSING_CHOICE_DESTINATION", source.getId(), choice.getId(),
                        "Connect this choice to a destination scene.");
            } else if (!ids.contains(destination.getId()) || !belongsTo(destination, experienceId)) {
                issue(issues, "INVALID_CHOICE_DESTINATION", source.getId(), choice.getId(),
                        "Choice destination must belong to the same experience.");
            } else if (source.getType() == SceneType.DECISION && ids.contains(source.getId())) {
                edges.get(source.getId()).add(destination.getId());
            }
        }
        for (Scene scene : scenes) {
            List<Choice> outgoing = choicesByScene.getOrDefault(scene.getId(), List.of());
            Scene next = scene.getNextScene();
            if (scene.getType() == SceneType.ENDING && (next != null || !outgoing.isEmpty())) {
                issue(issues, "ENDING_HAS_OUTGOING_CONNECTION", scene.getId(), null,
                        "Ending scenes cannot have outgoing connections.");
            }
            if (scene.getType() == SceneType.DECISION && outgoing.size() < 2) {
                issue(issues, "DECISION_NEEDS_CHOICES", scene.getId(), null,
                        "A ready decision scene needs at least two choices.");
            }
            if (scene.getType() == SceneType.DECISION && next != null) {
                issue(issues, "DECISION_HAS_DEFAULT_CONNECTION", scene.getId(), next.getId(),
                        "Decision scenes use choices instead of a default next scene.");
            }
            if (next == null && scene.getType() != SceneType.DECISION && scene.getType() != SceneType.ENDING) {
                issue(issues, "MISSING_NEXT_SCENE", scene.getId(), null,
                        "Connect this scene to the next scene, or change it to an ending.");
            }
            if (next != null) {
                if (!ids.contains(next.getId()) || !belongsTo(next, experienceId)) {
                    issue(issues, "INVALID_NEXT_SCENE", scene.getId(), next.getId(),
                            "Default next scene must belong to the same experience.");
                } else if (scene.getType() != SceneType.ENDING && scene.getType() != SceneType.DECISION) {
                    edges.get(scene.getId()).add(next.getId());
                }
            }
        }
        for (SceneBlock block : blocks) {
            if (!ids.contains(block.getScene().getId())) {
                issue(issues, "INVALID_BLOCK_SCENE", block.getScene().getId(), block.getId(),
                        "Block scene must belong to this experience.");
            }
            if (block.getCharacter() != null && !experienceId.equals(block.getCharacter().getExperience().getId())) {
                issue(issues, "INVALID_CHARACTER_REFERENCE", block.getScene().getId(), block.getId(),
                        "Referenced character must belong to this experience.");
            }
            if (block.getMediaAsset() != null && !experienceId.equals(block.getMediaAsset().getExperience().getId())) {
                issue(issues, "INVALID_MEDIA_REFERENCE", block.getScene().getId(), block.getId(),
                        "Referenced media must belong to this experience.");
            }
        }
        // Without a valid start, reachability has no meaning; report its root cause once instead.
        if (startSceneId != null && ids.contains(startSceneId)) {
            Set<UUID> reachable = new HashSet<>();
            ArrayDeque<UUID> pending = new ArrayDeque<>();
            pending.add(startSceneId);
            while (!pending.isEmpty()) {
                UUID id = pending.removeFirst();
                if (reachable.add(id)) {
                    pending.addAll(edges.getOrDefault(id, List.of()));
                }
            }
            for (Scene scene : scenes) {
                if (!reachable.contains(scene.getId())) {
                    issue(issues, "UNREACHABLE_SCENE", scene.getId(), null,
                            "This scene cannot be reached from the configured start scene.");
                }
            }
        }
        return new ValidationResponse(issues.isEmpty(), List.copyOf(issues));
    }

    private boolean belongsTo(Scene scene, UUID experienceId) {
        return experienceId.equals(scene.getChapter().getExperience().getId());
    }

    private void issue(List<ValidationIssue> issues, String code, UUID sceneId, UUID relatedId, String message) {
        issues.add(new ValidationIssue(code, sceneId, relatedId, message));
    }
}
