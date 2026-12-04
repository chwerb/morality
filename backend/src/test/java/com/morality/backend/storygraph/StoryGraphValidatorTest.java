package com.morality.backend.storygraph;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.character.Character;
import com.morality.backend.experience.Experience;
import com.morality.backend.media.MediaAsset;
import com.morality.backend.story.BlockType;
import com.morality.backend.story.Choice;
import com.morality.backend.story.Scene;
import com.morality.backend.story.SceneBlock;
import com.morality.backend.story.SceneType;
import com.morality.backend.storygraph.GraphDtos.ValidationIssue;
import com.morality.backend.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StoryGraphValidatorTest {
    private final StoryGraphValidator validator = new StoryGraphValidator();
    private final UUID experienceId = UUID.randomUUID();
    private final Chapter chapter = chapter(experienceId);

    @Test
    void emptyDraftReportsMissingStartWithoutMutatingAnything() {
        var result = validator.validate(experienceId, null, List.of(), List.of(), List.of());
        assertThat(result.ready()).isFalse();
        assertThat(result.issues()).extracting(ValidationIssue::code).containsExactly("INVALID_START_SCENE");
    }

    @Test
    void connectedNarrativeAndEndingAreReady() {
        Scene ending = scene(SceneType.ENDING, null);
        Scene narrative = scene(SceneType.NARRATIVE, ending);
        var result = validator.validate(experienceId, narrative.getId(), List.of(narrative, ending), List.of(), List.of());
        assertThat(result.ready()).isTrue();
        assertThat(result.issues()).isEmpty();
    }

    @Test
    void decisionNeedsTwoChoicesAndEveryChoiceNeedsDestination() {
        Scene decision = scene(SceneType.DECISION, null);
        Choice incomplete = choice(decision, null, 1);
        var result = validator.validate(experienceId, decision.getId(), List.of(decision), List.of(), List.of(incomplete));
        assertThat(result.issues()).extracting(ValidationIssue::code)
                .containsExactlyInAnyOrder("DECISION_NEEDS_CHOICES", "MISSING_CHOICE_DESTINATION");
        assertThat(result.issues()).filteredOn(issue -> issue.code().equals("MISSING_CHOICE_DESTINATION"))
                .extracting(ValidationIssue::relatedId).containsExactly(incomplete.getId());
    }

    @Test
    void cyclesTerminateAndMayBeReadyWhenAllConnectionsAreValid() {
        Scene decision = scene(SceneType.DECISION, null);
        Scene narrative = scene(SceneType.NARRATIVE, decision);
        Choice loop = choice(decision, narrative, 1);
        Choice self = choice(decision, decision, 2);
        var result = validator.validate(experienceId, narrative.getId(), List.of(narrative, decision), List.of(), List.of(loop, self));
        assertThat(result.ready()).isTrue();
    }

    @Test
    void unreachableScenesAreReportedByTheirIdentifiers() {
        Scene start = scene(SceneType.ENDING, null);
        Scene isolated = scene(SceneType.ENDING, null);
        var result = validator.validate(experienceId, start.getId(), List.of(start, isolated), List.of(), List.of());
        assertThat(result.issues()).singleElement().satisfies(issue -> {
            assertThat(issue.code()).isEqualTo("UNREACHABLE_SCENE");
            assertThat(issue.sceneId()).isEqualTo(isolated.getId());
        });
    }

    @Test
    void foreignStartAndCrossExperienceConnectionsAreReported() {
        Scene foreign = new Scene(chapter(UUID.randomUUID()), "Other", SceneType.ENDING, 0, 0, null, null);
        ReflectionTestUtils.setField(foreign, "id", UUID.randomUUID());
        Scene narrative = scene(SceneType.NARRATIVE, foreign);
        Scene decision = scene(SceneType.DECISION, null);
        var result = validator.validate(experienceId, foreign.getId(), List.of(narrative, decision), List.of(),
                List.of(choice(decision, foreign, 1)));
        assertThat(result.issues()).extracting(ValidationIssue::code)
                .contains("INVALID_START_SCENE", "INVALID_NEXT_SCENE", "INVALID_CHOICE_DESTINATION");
    }

    @Test
    void endingConnectionsAndChoicesOnNonDecisionScenesAreInvalid() {
        Scene destination = scene(SceneType.ENDING, null);
        Scene ending = scene(SceneType.ENDING, destination);
        var result = validator.validate(experienceId, ending.getId(), List.of(ending, destination), List.of(),
                List.of(choice(ending, destination, 1)));
        assertThat(result.issues()).extracting(ValidationIssue::code)
                .contains("ENDING_HAS_OUTGOING_CONNECTION", "INVALID_CHOICE_SOURCE", "UNREACHABLE_SCENE");
    }

    @Test
    void reportsIncompleteNarrativeAndInvalidCharacterReferences() {
        Scene narrative = scene(SceneType.REFLECTION, null);
        Character foreign = new Character(chapter(UUID.randomUUID()).getExperience(), "Foreign", null);
        SceneBlock block = new SceneBlock(narrative, BlockType.DIALOGUE, 1, "Text", foreign, null, null);
        ReflectionTestUtils.setField(block, "id", UUID.randomUUID());
        var result = validator.validate(experienceId, narrative.getId(), List.of(narrative), List.of(block), List.of());
        assertThat(result.issues()).extracting(ValidationIssue::code)
                .containsExactlyInAnyOrder("MISSING_NEXT_SCENE", "INVALID_CHARACTER_REFERENCE");
    }

    @Test
    void reportsMediaBelongingToAnotherExperience() {
        Scene ending = scene(SceneType.ENDING, null);
        MediaAsset foreign = new MediaAsset(chapter(UUID.randomUUID()).getExperience(), "image.png",
                UUID.randomUUID() + ".png", "image/png", 10);
        SceneBlock block = new SceneBlock(ending, BlockType.IMAGE, 1, null, null, foreign, null);
        ReflectionTestUtils.setField(block, "id", UUID.randomUUID());
        var result = validator.validate(experienceId, ending.getId(), List.of(ending), List.of(block), List.of());
        assertThat(result.issues()).singleElement().satisfies(issue -> {
            assertThat(issue.code()).isEqualTo("INVALID_MEDIA_REFERENCE");
            assertThat(issue.relatedId()).isEqualTo(block.getId());
        });
    }

    private Scene scene(SceneType type, Scene next) {
        Scene scene = new Scene(chapter, type.name(), type, 12, 24, next, null);
        ReflectionTestUtils.setField(scene, "id", UUID.randomUUID());
        return scene;
    }

    private Choice choice(Scene scene, Scene destination, int position) {
        Choice choice = new Choice(scene, "Choose", position, destination);
        ReflectionTestUtils.setField(choice, "id", UUID.randomUUID());
        return choice;
    }

    private Chapter chapter(UUID experienceId) {
        Experience experience = new Experience("Story", null, new User("writer@example.com", "Writer", "test"));
        ReflectionTestUtils.setField(experience, "id", experienceId);
        return new Chapter(experience, "Chapter", null, 1);
    }
}
