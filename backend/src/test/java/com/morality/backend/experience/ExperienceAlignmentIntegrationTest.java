package com.morality.backend.experience;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.character.Character;
import com.morality.backend.character.CharacterRepository;
import com.morality.backend.security.JwtService;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ExperienceAlignmentIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired CharacterRepository characters;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate jdbc;

    private User owner;
    private String token;

    @BeforeEach
    void setUp() {
        chapters.deleteAll();
        characters.deleteAll();
        experiences.deleteAll();
        users.deleteAll();
        owner = users.saveAndFlush(new User("alignment@example.com", "Writer", "test-hash"));
        token = jwt.issue(owner);
    }

    @Test
    void metadataRoundTripsAndLegacyUpdatesDoNotEraseAddedFields() throws Exception {
        String response = asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Crossing", "description":"A long description", "summary":"  A question of loyalty and duty.  ",
                 "theme":"  Justice & loyalty  ", "estimatedMinutes":20,"status":"DRAFT"}
                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.summary").value("A question of loyalty and duty."))
                .andExpect(jsonPath("$.theme").value("Justice & loyalty"))
                .andExpect(jsonPath("$.estimatedMinutes").value(20))
                .andExpect(jsonPath("$.sceneCount").isEmpty())
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(response).get("id").asString();
        String path = "/api/experiences/" + id;
        asOwner(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Legacy update\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").isEmpty())
                .andExpect(jsonPath("$.summary").value("A question of loyalty and duty."))
                .andExpect(jsonPath("$.theme").value("Justice & loyalty"))
                .andExpect(jsonPath("$.estimatedMinutes").value(20));
        asOwner(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Revised", "summary":null, "theme":null, "estimatedMinutes":null}
                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary").value("A question of loyalty and duty."));
        asOwner(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Revised", "summary":"A new introduction.", "theme":"Identity", "estimatedMinutes":240}
                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estimatedMinutes").value(240));
        Experience stored = experiences.findById(java.util.UUID.fromString(id)).orElseThrow();
        assertThat(stored.getSummary()).isEqualTo("A new introduction.");
        assertThat(stored.getTheme()).isEqualTo("Identity");
        assertThat(stored.getEstimatedMinutes()).isEqualTo(240);
        asOwner(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("Identity"));
        asOwner(get("/api/experiences")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].summary").value("A new introduction."));
    }

    @Test
    void legacyDraftsHaveUnknownMetadataAndCountsFollowActualChildRecords() throws Exception {
        Experience experience = experiences.saveAndFlush(new Experience("Legacy", "Preserved", owner));
        String path = "/api/experiences/" + experience.getId();
        asOwner(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.summary").isEmpty())
                .andExpect(jsonPath("$.theme").isEmpty()).andExpect(jsonPath("$.estimatedMinutes").isEmpty())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.chapterCount").value(0)).andExpect(jsonPath("$.characterCount").value(0))
                .andExpect(jsonPath("$.sceneCount").isEmpty());
        Chapter chapter = chapters.saveAndFlush(new Chapter(experience, "First", null, 1));
        Character character = characters.saveAndFlush(new Character(experience, "Mira", null));
        asOwner(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.chapterCount").value(1))
                .andExpect(jsonPath("$.characterCount").value(1));
        asOwner(get("/api/experiences")).andExpect(status().isOk()).andExpect(jsonPath("$[0].chapterCount").value(1));
        chapters.deleteById(chapter.getId());
        characters.deleteById(character.getId());
        asOwner(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.chapterCount").value(0))
                .andExpect(jsonPath("$.characterCount").value(0));
    }

    @Test
    void publicationCannotBeClaimedAndPersistedLifecycleCannotBeChangedByMetadata() throws Exception {
        asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Invalid publication\",\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        assertThat(experiences.count()).isZero();
        Experience experience = experiences.saveAndFlush(new Experience("Draft", null, owner));
        String path = "/api/experiences/" + experience.getId();
        asOwner(put(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Not saved\",\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isConflict());
        assertThat(experiences.findById(experience.getId()).orElseThrow().getTitle()).isEqualTo("Draft");
        // Simulate a future/imported lifecycle row, not a publishing implementation.
        jdbc.update("UPDATE experiences SET status = 'PUBLISHED' WHERE id = ?", experience.getId());
        asOwner(put(path).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Metadata only\",\"status\":\"DRAFT\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        asOwner(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"summary\":\"short\"", "\"summary\":\"          \"", "\"theme\":\"  ab  \"",
            "\"estimatedMinutes\":0", "\"estimatedMinutes\":241", "\"estimatedMinutes\":1.5",
            "\"status\":\"published\"", "\"status\":\"ARCHIVED\"", "\"status\":0"
    })
    void invalidAddedMetadataReturns400WithoutMutation(String field) throws Exception {
        Experience experience = experiences.saveAndFlush(new Experience("Original", null, owner));
        String body = "{\"title\":\"New title\"," + field + "}";
        asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        asOwner(put("/api/experiences/" + experience.getId()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(experiences.count()).isEqualTo(1);
        assertThat(experiences.findById(experience.getId()).orElseThrow().getTitle()).isEqualTo("Original");
    }

    @Test
    void addedMetadataLengthLimitsAreValidatedAndOwnershipStillProtectsUpdates() throws Exception {
        for (String field : new String[]{"\"summary\":\"" + "s".repeat(281) + "\"", "\"theme\":\"" + "t".repeat(81) + "\""}) {
            asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Title\"," + field + "}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors").exists());
        }
        User other = users.saveAndFlush(new User("other-alignment@example.com", "Other", "test-hash"));
        Experience privateExperience = experiences.saveAndFlush(new Experience("Private", null, other));
        asOwner(put("/api/experiences/" + privateExperience.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Stolen\",\"theme\":\"Justice\",\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isForbidden());
        assertThat(experiences.findById(privateExperience.getId()).orElseThrow().getTheme()).isNull();
    }

    @Test
    void swaggerExposesMetadataConstraintsAndPublicationConflict() throws Exception {
        asOwner(get("/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.ExperienceRequest.properties.summary.maxLength").value(280))
                .andExpect(jsonPath("$.components.schemas.ExperienceRequest.properties.estimatedMinutes.maximum").value(240))
                .andExpect(jsonPath("$.components.schemas.ExperienceResponse.properties.sceneCount").exists())
                .andExpect(jsonPath("$.paths['/api/experiences'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/experiences/{id}'].put.responses['409']").exists());
    }

    private ResultActions asOwner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
