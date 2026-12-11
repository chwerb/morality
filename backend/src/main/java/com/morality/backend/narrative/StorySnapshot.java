package com.morality.backend.narrative;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.morality.backend.character.CharacterResponse;
import com.morality.backend.story.SceneType;
import com.morality.backend.story.StoryDtos.BlockResponse;
import com.morality.backend.story.StoryDtos.ChoiceResponse;
import com.morality.backend.story.StoryDtos.SceneResponse;
import com.morality.backend.storygraph.GraphDtos.GraphResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.morality.backend.narrative.NarrativeDtos.*;

// Read the Wave 4 snapshot format, never the mutable authoring tables.
@JsonIgnoreProperties(ignoreUnknown = true)
record StorySnapshot(int schemaVersion, List<CharacterResponse> characters, GraphResponse graph) {
    SceneResponse scene(UUID id) {
        return graph.scenes().stream().filter(scene -> scene.id().equals(id)
                        && scene.experienceId().equals(graph.experienceId()))
                .findFirst().orElseThrow(StorySnapshot::unavailable);
    }

    List<BlockResponse> blocks(UUID sceneId) {
        return graph.blocks().stream().filter(block -> block.sceneId().equals(sceneId))
                .sorted(Comparator.comparingInt(BlockResponse::position).thenComparing(BlockResponse::id)).toList();
    }

    List<ChoiceResponse> choices(UUID sceneId) {
        return graph.choices().stream().filter(choice -> choice.sceneId().equals(sceneId))
                .sorted(Comparator.comparingInt(ChoiceResponse::position).thenComparing(ChoiceResponse::id)).toList();
    }

    CurrentScene currentScene(UUID sceneId) {
        SceneResponse scene = scene(sceneId);
        List<BlockResponse> blocks = blocks(sceneId);
        Set<UUID> characterIds = blocks.stream().map(BlockResponse::characterId).collect(Collectors.toSet());
        List<SceneCharacter> speakers = characters.stream().filter(character -> characterIds.contains(character.id()))
                .map(character -> new SceneCharacter(character.id(), character.name())).toList();
        List<AvailableChoice> available = scene.type() == SceneType.DECISION
                ? choices(sceneId).stream().map(choice -> new AvailableChoice(
                        choice.id(), choice.label(), choice.position())).toList()
                : List.of();
        boolean canContinue = scene.type() != SceneType.DECISION && scene.type() != SceneType.ENDING
                && scene.nextSceneId() != null;
        return new CurrentScene(scene.id(), scene.title(), scene.type(), scene.appearance(), blocks, speakers,
                available, canContinue);
    }

    static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Published story is unavailable");
    }
}
