package com.morality.backend.experience;

import com.morality.backend.chapter.ChapterController;
import com.morality.backend.chapter.ChapterRequest;
import com.morality.backend.chapter.ChapterResponse;
import com.morality.backend.chapter.ChapterService;
import com.morality.backend.character.CharacterController;
import com.morality.backend.character.CharacterRequest;
import com.morality.backend.character.CharacterResponse;
import com.morality.backend.character.CharacterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP mapping and validation unit tests. Authentication is exercised by the real security integration. */
@ExtendWith(MockitoExtension.class)
class ExperienceApiTest {

    private static final UUID EXPERIENCE_ID = UUID.fromString("ad808dc4-54f2-48e9-ac4d-ffca3f0dc01b");
    private static final UUID CHILD_ID = UUID.fromString("07d3423c-6bcd-460f-ab3b-d1ecfa74ba86");
    private static final UUID OWNER_ID = UUID.fromString("55b0af61-af5e-4ac5-8d05-e10972c63fb8");
    private static final String ROOT = "/api/experiences";
    private static final String ITEM = ROOT + "/" + EXPERIENCE_ID;
    private static final String CHAPTERS = ITEM + "/chapters";
    private static final String CHARACTERS = ITEM + "/characters";

    @Mock ExperienceService experiences;
    @Mock ChapterService chapters;
    @Mock CharacterService characters;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ExperienceController(experiences),
                        new ChapterController(chapters), new CharacterController(characters))
                .setControllerAdvice(new ExperienceApiExceptionHandler()).build();
    }

    @Test
    void createExperienceReturns201LocationAndSafeMetadata() throws Exception {
        when(experiences.create(new ExperienceRequest("Crossing", null))).thenReturn(experience());

        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Crossing\"}"))
                .andExpect(status().isCreated()).andExpect(header().string("Location", ITEM))
                .andExpect(jsonPath("$.id").value(EXPERIENCE_ID.toString()))
                .andExpect(jsonPath("$.ownerId").value(OWNER_ID.toString()))
                .andExpect(jsonPath("$.owner").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void createChapterReturns201AndNestedLocation() throws Exception {
        when(chapters.create(EXPERIENCE_ID, new ChapterRequest("Arrival", null, 1))).thenReturn(chapter());

        mvc.perform(post(CHAPTERS).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Arrival\",\"position\":1}"))
                .andExpect(status().isCreated()).andExpect(header().string("Location", CHAPTERS + "/" + CHILD_ID))
                .andExpect(jsonPath("$.experienceId").value(EXPERIENCE_ID.toString()));
    }

    @Test
    void createCharacterReturns201AndNestedLocation() throws Exception {
        when(characters.create(EXPERIENCE_ID, new CharacterRequest("Mira", null))).thenReturn(character());

        mvc.perform(post(CHARACTERS).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mira\"}"))
                .andExpect(status().isCreated()).andExpect(header().string("Location", CHARACTERS + "/" + CHILD_ID))
                .andExpect(jsonPath("$.experienceId").value(EXPERIENCE_ID.toString()));
    }

    @Test
    void readsAndListsUseCorrectResourceRoutes() throws Exception {
        when(experiences.list()).thenReturn(List.of(experience()));
        when(experiences.get(EXPERIENCE_ID)).thenReturn(experience());
        when(chapters.list(EXPERIENCE_ID)).thenReturn(List.of(chapter()));
        when(chapters.get(EXPERIENCE_ID, CHILD_ID)).thenReturn(chapter());
        when(characters.list(EXPERIENCE_ID)).thenReturn(List.of(character()));
        when(characters.get(EXPERIENCE_ID, CHILD_ID)).thenReturn(character());

        mvc.perform(get(ROOT)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(EXPERIENCE_ID.toString()));
        mvc.perform(get(ITEM)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Crossing"));
        mvc.perform(get(CHAPTERS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].position").value(1));
        mvc.perform(get(CHAPTERS + "/" + CHILD_ID)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Arrival"));
        mvc.perform(get(CHARACTERS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Mira"));
        mvc.perform(get(CHARACTERS + "/" + CHILD_ID)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Mira"));
    }

    @Test
    void updatesReturn200AndPassBothParentAndChildIds() throws Exception {
        when(experiences.update(EXPERIENCE_ID, new ExperienceRequest("Crossing", null))).thenReturn(experience());
        when(chapters.update(EXPERIENCE_ID, CHILD_ID, new ChapterRequest("Arrival", null, 1))).thenReturn(chapter());
        when(characters.update(EXPERIENCE_ID, CHILD_ID, new CharacterRequest("Mira", null))).thenReturn(character());

        mvc.perform(put(ITEM).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Crossing\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(EXPERIENCE_ID.toString()));
        mvc.perform(put(CHAPTERS + "/" + CHILD_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Arrival\",\"position\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(CHILD_ID.toString()));
        mvc.perform(put(CHARACTERS + "/" + CHILD_ID).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mira\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(CHILD_ID.toString()));
    }

    @Test
    void deletesReturn204WithoutBodies() throws Exception {
        mvc.perform(delete(ITEM)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(delete(CHAPTERS + "/" + CHILD_ID)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(delete(CHARACTERS + "/" + CHILD_ID)).andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(experiences).delete(EXPERIENCE_ID);
        verify(chapters).delete(EXPERIENCE_ID, CHILD_ID);
        verify(characters).delete(EXPERIENCE_ID, CHILD_ID);
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void beanValidationRejectsInvalidCreateAndUpdateBodies(String route, String body) throws Exception {
        mvc.perform(post(route).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        String updateRoute = route.equals(ROOT) ? ITEM : route + "/" + CHILD_ID;
        mvc.perform(put(updateRoute).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(experiences, chapters, characters);
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                Arguments.of(ROOT, "{}"),
                Arguments.of(ROOT, "{\"title\":\"   \"}"),
                Arguments.of(ROOT, "{\"title\":\"" + "a".repeat(161) + "\"}"),
                Arguments.of(ROOT, "{\"title\":\"Valid\",\"description\":\"" + "a".repeat(10001) + "\"}"),
                Arguments.of(CHAPTERS, "{\"title\":\"Valid\"}"),
                Arguments.of(CHAPTERS, "{\"title\":\"Valid\",\"position\":0}"),
                Arguments.of(CHAPTERS, "{\"title\":\"Valid\",\"position\":-1}"),
                Arguments.of(CHAPTERS, "{\"title\":\" \",\"position\":1}"),
                Arguments.of(CHAPTERS, "{\"title\":\"" + "a".repeat(161) + "\",\"position\":1}"),
                Arguments.of(CHAPTERS, "{\"title\":\"Valid\",\"position\":1,\"description\":\"" + "a".repeat(10001) + "\"}"),
                Arguments.of(CHARACTERS, "{}"),
                Arguments.of(CHARACTERS, "{\"name\":\"   \"}"),
                Arguments.of(CHARACTERS, "{\"name\":\"" + "a".repeat(121) + "\"}"),
                Arguments.of(CHARACTERS, "{\"name\":\"Valid\",\"description\":\"" + "a".repeat(10001) + "\"}")
        );
    }

    @Test
    void malformedUuidAndJsonReturn400BeforeCallingServices() throws Exception {
        mvc.perform(get(ROOT + "/invalid-uuid")).andExpect(status().isBadRequest());
        mvc.perform(post(ROOT).contentType(MediaType.APPLICATION_JSON).content("{")).andExpect(status().isBadRequest());
        verifyNoInteractions(experiences, chapters, characters);
    }

    @Test
    void missingResourcesAndBusinessConflictsKeepTheirHttpStatus() throws Exception {
        when(experiences.get(EXPERIENCE_ID)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Missing"));
        when(chapters.create(any(), any())).thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Position occupied"));

        mvc.perform(get(ITEM)).andExpect(status().isNotFound());
        mvc.perform(post(CHAPTERS).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Arrival\",\"position\":1}"))
                .andExpect(status().isConflict());
    }

    @Test
    void databaseConstraintRacesReturn409WithoutSqlDetails() throws Exception {
        when(chapters.create(any(), any())).thenThrow(new DataIntegrityViolationException("private SQL constraint details"));

        mvc.perform(post(CHAPTERS).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Arrival\",\"position\":1}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("The change conflicts with existing content. Check chapter positions and dependent records."));
    }

    private ExperienceResponse experience() {
        return new ExperienceResponse(EXPERIENCE_ID, "Crossing", null, OWNER_ID, Instant.EPOCH, Instant.EPOCH);
    }

    private ChapterResponse chapter() {
        return new ChapterResponse(CHILD_ID, EXPERIENCE_ID, "Arrival", null, 1);
    }

    private CharacterResponse character() {
        return new CharacterResponse(CHILD_ID, EXPERIENCE_ID, "Mira", null);
    }
}
