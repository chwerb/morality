package com.morality.backend.chapter;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import com.morality.backend.story.SceneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChapterServiceTest {

    @Mock ChapterRepository chapters;
    @Mock ExperienceService experiences;
    @Mock Experience experience;
    @Mock SceneRepository scenes;

    private ChapterService service;
    private final UUID experienceId = UUID.randomUUID();
    private final UUID chapterId = UUID.randomUUID();
    private final ChapterRequest request = new ChapterRequest(" Arrival ", "Description", 2);

    @BeforeEach
    void setUp() {
        service = new ChapterService(chapters, experiences, scenes);
    }

    @Test
    void createUsesOwnedParentAndRequestedPosition() {
        when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenReturn(experience);
        when(experience.getId()).thenReturn(experienceId);
        when(chapters.saveAndFlush(any(Chapter.class))).thenAnswer(invocation -> {
            Chapter chapter = invocation.getArgument(0);
            assertThat(chapter.getExperience()).isSameAs(experience);
            ReflectionTestUtils.setField(chapter, "id", chapterId);
            return chapter;
        });

        ChapterResponse response = service.create(experienceId, request);

        assertThat(response.id()).isEqualTo(chapterId);
        assertThat(response.experienceId()).isEqualTo(experienceId);
        assertThat(response.title()).isEqualTo("Arrival");
        assertThat(response.position()).isEqualTo(2);
    }

    @Test
    void listChecksParentAndUsesPositionOrdering() {
        Chapter chapter = chapter();
        when(chapters.findAllByExperience_IdOrderByPositionAsc(experienceId)).thenReturn(List.of(chapter));

        assertThat(service.list(experienceId)).extracting(ChapterResponse::id).containsExactly(chapterId);
        verify(experiences).requireOwnedExperience(experienceId);
    }

    @Test
    void getUsesBothChapterIdAndParentId() {
        when(chapters.findByIdAndExperience_Id(chapterId, experienceId)).thenReturn(Optional.of(chapter()));

        assertThat(service.get(experienceId, chapterId).id()).isEqualTo(chapterId);
        verify(experiences).requireOwnedExperience(experienceId);
    }

    @Test
    void updateReplacesMetadataWithoutChangingParent() {
        Chapter chapter = chapter();
        when(chapters.findByIdAndExperience_Id(chapterId, experienceId)).thenReturn(Optional.of(chapter));
        when(chapters.saveAndFlush(chapter)).thenReturn(chapter);

        ChapterResponse response = service.update(experienceId, chapterId, request);

        assertThat(response.title()).isEqualTo("Arrival");
        assertThat(response.position()).isEqualTo(2);
        assertThat(chapter.getExperience()).isSameAs(experience);
        verify(experiences).requireOwnedExperienceForUpdate(experienceId);
    }

    @Test
    void createRejectsOccupiedPosition() {
        when(chapters.existsByExperience_IdAndPosition(experienceId, 2)).thenReturn(true);

        assertThatThrownBy(() -> service.create(experienceId, request))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(chapters, never()).saveAndFlush(any());
    }

    @Test
    void updateRejectsAnotherChaptersPositionWithoutMutatingEntity() {
        Chapter chapter = new Chapter(experience, "Original", null, 1);
        when(chapters.findByIdAndExperience_Id(chapterId, experienceId)).thenReturn(Optional.of(chapter));
        when(chapters.existsByExperience_IdAndPositionAndIdNot(experienceId, 2, chapterId)).thenReturn(true);

        assertThatThrownBy(() -> service.update(experienceId, chapterId, request))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(chapter.getTitle()).isEqualTo("Original");
        assertThat(chapter.getPosition()).isEqualTo(1);
        verify(chapters, never()).saveAndFlush(any());
    }

    @Test
    void deleteRemovesChapterAndFlushesConstraints() {
        Chapter chapter = chapter();
        when(chapters.findByIdAndExperience_Id(chapterId, experienceId)).thenReturn(Optional.of(chapter));

        service.delete(experienceId, chapterId);

        verify(experiences).requireOwnedExperienceForUpdate(experienceId);
        verify(chapters).delete(chapter);
        verify(chapters).flush();
    }

    @ParameterizedTest
    @ValueSource(strings = {"get", "update", "delete"})
    void missingOrDifferentParentChapterReturns404(String operation) {
        when(chapters.findByIdAndExperience_Id(chapterId, experienceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> run(operation))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        if (operation.equals("get")) {
            verify(experiences).requireOwnedExperience(experienceId);
        } else {
            verify(experiences).requireOwnedExperienceForUpdate(experienceId);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"list", "get", "create", "update", "delete", "reorder"})
    void everyOperationChecksOwnershipBeforeAccessingChapters(String operation) {
        if (operation.equals("get") || operation.equals("list")) {
            when(experiences.requireOwnedExperience(experienceId)).thenThrow(new AccessDeniedException("Denied"));
        } else {
            when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenThrow(new AccessDeniedException("Denied"));
        }

        assertThatThrownBy(() -> run(operation)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(chapters, scenes);
    }

    @Test
    void reorderStagesNegativePositionsBeforeAssigningContiguousOrder() {
        Chapter first = chapter();
        Chapter second = new Chapter(experience, "Second", null, Integer.MAX_VALUE);
        UUID secondId = UUID.randomUUID();
        ReflectionTestUtils.setField(second, "id", secondId);
        when(chapters.findAllByExperience_IdOrderByPositionAsc(experienceId)).thenReturn(List.of(first, second));
        doAnswer(invocation -> {
            assertThat(first.getPosition()).isEqualTo(-1);
            assertThat(second.getPosition()).isEqualTo(-2);
            return null;
        }).doAnswer(invocation -> {
            assertThat(second.getPosition()).isEqualTo(1);
            assertThat(first.getPosition()).isEqualTo(2);
            return null;
        }).when(chapters).flush();

        List<ChapterResponse> response = service.reorder(experienceId,
                new ChapterReorderRequest(List.of(secondId, chapterId)));

        assertThat(response).extracting(ChapterResponse::id).containsExactly(secondId, chapterId);
        assertThat(response).extracting(ChapterResponse::sceneCount).containsExactly(0L, 0L);
        verify(experiences).requireOwnedExperienceForUpdate(experienceId);
        verify(chapters, times(2)).flush();
    }

    @ParameterizedTest
    @ValueSource(strings = {"duplicate", "missing", "foreign", "null", "noList"})
    void invalidReorderDoesNotChangeAnyChapter(String invalid) {
        Chapter chapter = chapter();
        when(chapters.findAllByExperience_IdOrderByPositionAsc(experienceId)).thenReturn(List.of(chapter));
        List<UUID> ids = switch (invalid) {
            case "duplicate" -> List.of(chapterId, chapterId);
            case "missing" -> List.of();
            case "foreign" -> List.of(UUID.randomUUID());
            case "null" -> java.util.Arrays.asList((UUID) null);
            default -> null;
        };

        assertThatThrownBy(() -> service.reorder(experienceId, new ChapterReorderRequest(ids)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(chapter.getPosition()).isEqualTo(1);
        verify(chapters, never()).flush();
    }

    private void run(String operation) {
        switch (operation) {
            case "list" -> service.list(experienceId);
            case "get" -> service.get(experienceId, chapterId);
            case "create" -> service.create(experienceId, request);
            case "update" -> service.update(experienceId, chapterId, request);
            case "delete" -> service.delete(experienceId, chapterId);
            case "reorder" -> service.reorder(experienceId, new ChapterReorderRequest(List.of(chapterId)));
            default -> throw new IllegalArgumentException(operation);
        }
    }

    private Chapter chapter() {
        Chapter chapter = new Chapter(experience, "Original", null, 1);
        ReflectionTestUtils.setField(chapter, "id", chapterId);
        return chapter;
    }
}
