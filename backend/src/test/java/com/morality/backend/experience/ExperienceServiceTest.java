package com.morality.backend.experience;

import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.character.CharacterRepository;
import com.morality.backend.security.CurrentUserService;
import com.morality.backend.story.SceneRepository;
import com.morality.backend.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExperienceServiceTest {

    @Mock ExperienceRepository experiences;
    @Mock ChapterRepository chapters;
    @Mock CharacterRepository characters;
    @Mock CurrentUserService currentUser;
    @Mock User owner;
    @Mock SceneRepository scenes;

    private ExperienceService service;
    private final UUID userId = UUID.randomUUID();
    private final UUID experienceId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new ExperienceService(experiences, chapters, characters, currentUser, scenes);
    }

    @Test
    void createAssignsAuthenticatedOwnerAndReturnsGeneratedMetadata() {
        when(currentUser.requireUser()).thenReturn(owner);
        when(owner.getId()).thenReturn(userId);
        when(experiences.saveAndFlush(any(Experience.class))).thenAnswer(invocation -> {
            Experience experience = invocation.getArgument(0);
            ReflectionTestUtils.setField(experience, "id", experienceId);
            experience.initializeTimestamps();
            return experience;
        });

        ExperienceResponse response = service.create(new ExperienceRequest("  Crossing  ", "A description"));

        assertThat(response.id()).isEqualTo(experienceId);
        assertThat(response.ownerId()).isEqualTo(userId);
        assertThat(response.title()).isEqualTo("Crossing");
        assertThat(response.description()).isEqualTo("A description");
        assertThat(response.createdAt()).isNotNull().isEqualTo(response.updatedAt());
        ArgumentCaptor<Experience> saved = ArgumentCaptor.forClass(Experience.class);
        verify(experiences).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getOwner()).isSameAs(owner);
    }

    @Test
    void listIsRestrictedToAuthenticatedOwner() {
        when(currentUser.requireUserId()).thenReturn(userId);
        Experience owned = ownedExperience();
        when(experiences.findAllByOwner_IdOrderByUpdatedAtDescIdAsc(userId)).thenReturn(List.of(owned));

        assertThat(service.list()).extracting(ExperienceResponse::id).containsExactly(experienceId);
        verify(experiences, never()).findAll();
    }

    @Test
    void getReturnsOwnedExperience() {
        when(currentUser.requireUserId()).thenReturn(userId);
        Experience owned = ownedExperience();
        when(experiences.findById(experienceId)).thenReturn(Optional.of(owned));
        assertThat(service.get(experienceId).ownerId()).isEqualTo(userId);
    }

    @Test
    void updateChangesMetadataWithoutTransferringOwnership() {
        Experience owned = givenOwnedExperience();
        when(experiences.saveAndFlush(owned)).thenReturn(owned);

        ExperienceResponse response = service.update(experienceId, new ExperienceRequest(" New title ", null));

        assertThat(response.title()).isEqualTo("New title");
        assertThat(response.description()).isNull();
        assertThat(owned.getOwner()).isSameAs(owner);
    }

    @ParameterizedTest
    @ValueSource(strings = {"get", "update", "delete", "nested"})
    void rejectsOtherWritersBeforeMutationOrChildQueries(String operation) {
        when(currentUser.requireUserId()).thenReturn(UUID.randomUUID());
        Experience owned = ownedExperience();
        if (operation.equals("update") || operation.equals("delete")) {
            when(experiences.findByIdForUpdate(experienceId)).thenReturn(Optional.of(owned));
        } else {
            when(experiences.findById(experienceId)).thenReturn(Optional.of(owned));
        }

        assertThatThrownBy(() -> {
            switch (operation) {
                case "get" -> service.get(experienceId);
                case "update" -> service.update(experienceId, new ExperienceRequest("Stolen", null));
                case "delete" -> service.delete(experienceId);
                default -> service.requireOwnedExperience(experienceId);
            }
        }).isInstanceOf(AccessDeniedException.class);

        verify(experiences, never()).saveAndFlush(any());
        verify(experiences, never()).delete(any(Experience.class));
        verifyNoInteractions(chapters, characters, scenes);
    }

    @Test
    void missingExperienceReturns404() {
        when(currentUser.requireUserId()).thenReturn(userId);
        when(experiences.findById(experienceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(experienceId))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void unauthenticatedAccessStopsBeforeDatabaseLookup() {
        when(currentUser.requireUserId()).thenThrow(new AuthenticationCredentialsNotFoundException("Required"));

        assertThatThrownBy(() -> service.requireOwnedExperience(experienceId))
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        verifyNoInteractions(experiences, chapters, characters, scenes);
    }

    @Test
    void deleteRejectsExperienceWithChapters() {
        givenOwnedExperience();
        when(chapters.existsByExperience_Id(experienceId)).thenReturn(true);

        assertDeleteConflict();
        verifyNoInteractions(characters);
    }

    @Test
    void deleteRejectsExperienceWithCharacters() {
        givenOwnedExperience();
        when(characters.existsByExperience_Id(experienceId)).thenReturn(true);

        assertDeleteConflict();
    }

    @Test
    void deleteRemovesOnlyEmptyOwnedExperience() {
        Experience owned = givenOwnedExperience();

        service.delete(experienceId);

        verify(experiences).delete(owned);
        verify(experiences).flush();
    }

    private void assertDeleteConflict() {
        assertThatThrownBy(() -> service.delete(experienceId))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(experiences, never()).delete(any(Experience.class));
    }

    private Experience givenOwnedExperience() {
        when(currentUser.requireUserId()).thenReturn(userId);
        Experience owned = ownedExperience();
        when(experiences.findByIdForUpdate(experienceId)).thenReturn(Optional.of(owned));
        return owned;
    }

    private Experience ownedExperience() {
        when(owner.getId()).thenReturn(userId);
        Experience experience = new Experience("Original", "Description", owner);
        ReflectionTestUtils.setField(experience, "id", experienceId);
        return experience;
    }
}
