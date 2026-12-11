package com.morality.backend.character;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.EnumSource;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterServiceTest {

    @Mock CharacterRepository characters;
    @Mock ExperienceService experiences;
    @Mock Experience experience;

    private CharacterService service;
    private final UUID experienceId = UUID.randomUUID();
    private final UUID characterId = UUID.randomUUID();
    private final CharacterRequest request = new CharacterRequest(" Mira ", "Description");

    @BeforeEach
    void setUp() {
        service = new CharacterService(characters, experiences);
    }

    @Test
    void createUsesOwnedParentAndTrimsName() {
        when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenReturn(experience);
        when(experience.getId()).thenReturn(experienceId);
        when(characters.saveAndFlush(any(Character.class))).thenAnswer(invocation -> {
            Character character = invocation.getArgument(0);
            assertThat(character.getExperience()).isSameAs(experience);
            ReflectionTestUtils.setField(character, "id", characterId);
            return character;
        });

        CharacterResponse response = service.create(experienceId, request);

        assertThat(response.id()).isEqualTo(characterId);
        assertThat(response.experienceId()).isEqualTo(experienceId);
        assertThat(response.name()).isEqualTo("Mira");
        assertThat(response.role()).isEqualTo(CharacterRole.SUPPORTING);
    }

    @ParameterizedTest
    @EnumSource(CharacterRole.class)
    void createPersistsEachStudioNarrativeRole(CharacterRole role) {
        when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenReturn(experience);
        when(characters.saveAndFlush(any(Character.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CharacterResponse response = service.create(experienceId, new CharacterRequest("Mira", null, role));

        assertThat(response.role()).isEqualTo(role);
    }

    @Test
    void legacyUpdatePreservesPreviouslySelectedRole() {
        Character character = new Character(experience, "Original", null, CharacterRole.PROTAGONIST);
        when(characters.findByIdAndExperience_Id(characterId, experienceId)).thenReturn(Optional.of(character));
        when(characters.saveAndFlush(character)).thenReturn(character);

        CharacterResponse response = service.update(experienceId, characterId, request);

        assertThat(response.role()).isEqualTo(CharacterRole.PROTAGONIST);
        assertThat(response.name()).isEqualTo("Mira");
    }

    @Test
    void updateChangesRoleWhenExplicitlySupplied() {
        Character character = character();
        when(characters.findByIdAndExperience_Id(characterId, experienceId)).thenReturn(Optional.of(character));
        when(characters.saveAndFlush(character)).thenReturn(character);

        CharacterResponse response = service.update(experienceId, characterId,
                new CharacterRequest("Mira", "Description", CharacterRole.ANTAGONIST));

        assertThat(response.role()).isEqualTo(CharacterRole.ANTAGONIST);
        assertThat(character.getRole()).isEqualTo(CharacterRole.ANTAGONIST);
    }

    @Test
    void listChecksParentAndUsesNameOrdering() {
        when(characters.findAllByExperience_IdOrderByNameAscIdAsc(experienceId)).thenReturn(List.of(character()));

        assertThat(service.list(experienceId)).extracting(CharacterResponse::id).containsExactly(characterId);
        verify(experiences).requireOwnedExperience(experienceId);
    }

    @Test
    void getUsesBothCharacterIdAndParentId() {
        when(characters.findByIdAndExperience_Id(characterId, experienceId)).thenReturn(Optional.of(character()));

        assertThat(service.get(experienceId, characterId).id()).isEqualTo(characterId);
        verify(experiences).requireOwnedExperience(experienceId);
    }

    @Test
    void updateReplacesMetadataWithoutChangingParent() {
        Character character = character();
        when(characters.findByIdAndExperience_Id(characterId, experienceId)).thenReturn(Optional.of(character));
        when(characters.saveAndFlush(character)).thenReturn(character);

        CharacterResponse response = service.update(experienceId, characterId, request);

        assertThat(response.name()).isEqualTo("Mira");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(character.getExperience()).isSameAs(experience);
        verify(experiences).requireOwnedExperienceForUpdate(experienceId);
    }

    @Test
    void deleteRemovesCharacterAndFlushesConstraints() {
        Character character = character();
        when(characters.findByIdAndExperience_Id(characterId, experienceId)).thenReturn(Optional.of(character));

        service.delete(experienceId, characterId);

        verify(experiences).requireOwnedExperienceForUpdate(experienceId);
        verify(characters).delete(character);
        verify(characters).flush();
    }

    @ParameterizedTest
    @ValueSource(strings = {"get", "update", "delete"})
    void missingOrDifferentParentCharacterReturns404(String operation) {
        when(characters.findByIdAndExperience_Id(characterId, experienceId)).thenReturn(Optional.empty());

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
    @ValueSource(strings = {"list", "get", "create", "update", "delete"})
    void everyOperationChecksOwnershipBeforeAccessingCharacters(String operation) {
        if (operation.equals("list") || operation.equals("get")) {
            when(experiences.requireOwnedExperience(experienceId)).thenThrow(new AccessDeniedException("Denied"));
        } else {
            when(experiences.requireOwnedExperienceForUpdate(experienceId)).thenThrow(new AccessDeniedException("Denied"));
        }

        assertThatThrownBy(() -> run(operation)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(characters);
    }

    private void run(String operation) {
        switch (operation) {
            case "list" -> service.list(experienceId);
            case "get" -> service.get(experienceId, characterId);
            case "create" -> service.create(experienceId, request);
            case "update" -> service.update(experienceId, characterId, request);
            case "delete" -> service.delete(experienceId, characterId);
            default -> throw new IllegalArgumentException(operation);
        }
    }

    private Character character() {
        Character character = new Character(experience, "Original", null);
        ReflectionTestUtils.setField(character, "id", characterId);
        return character;
    }
}
