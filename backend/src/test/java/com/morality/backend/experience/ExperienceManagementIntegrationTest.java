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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:experience-management;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "JWT_SECRET=${random.value}${random.value}"
})
@AutoConfigureMockMvc
class ExperienceManagementIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired CharacterRepository characters;
    @Autowired JwtService jwt;

    private User owner;
    private String ownerToken;
    private String otherToken;

    @BeforeEach
    void setUp() {
        // This test's explicit datasource properties isolate these records from persistent PostgreSQL.
        chapters.deleteAll();
        characters.deleteAll();
        experiences.deleteAll();
        users.deleteAll();
        owner = users.saveAndFlush(new User("owner@example.com", "Owner", "unused-test-hash"));
        User other = users.saveAndFlush(new User("other@example.com", "Other", "unused-test-hash"));
        ownerToken = jwt.issue(owner);
        otherToken = jwt.issue(other);
    }

    @Test
    void completeCrudPersistsRelationshipsAndProtectsNonemptyExperience() throws Exception {
        JsonNode experience = body(asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\" Crossing \",\"description\":\"A story\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.ownerId").value(owner.getId().toString())));
        String root = "/api/experiences/" + experience.get("id").asString();
        String chapterRoot = root + "/chapters";
        String characterRoot = root + "/characters";
        JsonNode chapter = body(asOwner(post(chapterRoot).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Arrival\",\"position\":1}"))
                .andExpect(status().isCreated()));
        JsonNode character = body(asOwner(post(characterRoot).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Mira\"}"))
                .andExpect(status().isCreated()));
        String chapterPath = chapterRoot + "/" + chapter.get("id").asString();
        String characterPath = characterRoot + "/" + character.get("id").asString();

        asOwner(get(root)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Crossing"))
                .andExpect(jsonPath("$.createdAt").value(experience.get("createdAt").asString()));
        asOwner(get("/api/experiences")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        asOwner(get(chapterRoot)).andExpect(status().isOk()).andExpect(jsonPath("$[0].position").value(1));
        asOwner(get(characterRoot)).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Mira"));
        asOwner(get(chapterPath)).andExpect(status().isOk());
        asOwner(get(characterPath)).andExpect(status().isOk());
        asOwner(put(root).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Revised\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Revised"));
        asOwner(put(chapterPath).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Departure\",\"position\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.position").value(2));
        asOwner(put(characterPath).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Renamed\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Renamed"));

        Experience stored = experiences.findById(UUID.fromString(experience.get("id").asString())).orElseThrow();
        assertThat(stored.getCreatedAt()).isNotNull();
        assertThat(stored.getUpdatedAt()).isAfterOrEqualTo(stored.getCreatedAt());
        asOwner(delete(root)).andExpect(status().isConflict());
        asOwner(delete(chapterPath)).andExpect(status().isNoContent());
        asOwner(delete(root)).andExpect(status().isConflict());
        asOwner(delete(characterPath)).andExpect(status().isNoContent());
        asOwner(delete(root)).andExpect(status().isNoContent());
        asOwner(get(root)).andExpect(status().isNotFound());
        assertThat(experiences.count()).isZero();
        assertThat(chapters.count()).isZero();
        assertThat(characters.count()).isZero();
        assertThat(users.count()).isEqualTo(2);
    }

    @Test
    void otherWriterCannotReadOrMutateAnyOwnedResource() throws Exception {
        Experience experience = experiences.saveAndFlush(new Experience("Private", null, owner));
        Chapter chapter = chapters.saveAndFlush(new Chapter(experience, "Private chapter", null, 1));
        Character character = characters.saveAndFlush(new Character(experience, "Private character", null));
        String root = "/api/experiences/" + experience.getId();
        String chapterPath = root + "/chapters/" + chapter.getId();
        String characterPath = root + "/characters/" + character.getId();
        List<MockHttpServletRequestBuilder> attempts = List.of(
                get(root), put(root).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Stolen\"}"), delete(root),
                get(root + "/chapters"), get(chapterPath),
                post(root + "/chapters").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Stolen\",\"position\":2}"),
                put(chapterPath).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Stolen\",\"position\":2}"), delete(chapterPath),
                get(root + "/characters"), get(characterPath),
                post(root + "/characters").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Stolen\"}"),
                put(characterPath).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Stolen\"}"), delete(characterPath));
        for (MockHttpServletRequestBuilder attempt : attempts) {
            mvc.perform(attempt.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        mvc.perform(get("/api/experiences").header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        assertThat(experiences.findById(experience.getId()).orElseThrow().getTitle()).isEqualTo("Private");
        assertThat(chapters.count()).isEqualTo(1);
        assertThat(characters.count()).isEqualTo(1);
    }

    @Test
    void childIdsCannotBeUsedUnderDifferentOwnedParent() throws Exception {
        Experience first = experiences.saveAndFlush(new Experience("First", null, owner));
        Experience second = experiences.saveAndFlush(new Experience("Second", null, owner));
        Chapter chapter = chapters.saveAndFlush(new Chapter(first, "Chapter", null, 1));
        Character character = characters.saveAndFlush(new Character(first, "Character", null));
        String chapterPath = "/api/experiences/" + second.getId() + "/chapters/" + chapter.getId();
        String characterPath = "/api/experiences/" + second.getId() + "/characters/" + character.getId();
        for (MockHttpServletRequestBuilder attempt : List.of(get(chapterPath), delete(chapterPath),
                put(chapterPath).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Wrong\",\"position\":1}"),
                get(characterPath), delete(characterPath),
                put(characterPath).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Wrong\"}"))) {
            asOwner(attempt).andExpect(status().isNotFound());
        }
        assertThat(chapters.count()).isEqualTo(1);
        assertThat(characters.count()).isEqualTo(1);
    }

    @Test
    void managementRoutesRejectMissingAndInvalidTokens() throws Exception {
        String root = "/api/experiences/" + UUID.randomUUID();
        for (MockHttpServletRequestBuilder attempt : List.of(get("/api/experiences"), get(root),
                post("/api/experiences"), put(root), delete(root), get(root + "/chapters"),
                post(root + "/chapters"), get(root + "/characters"), post(root + "/characters"))) {
            mvc.perform(attempt).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
        mvc.perform(get("/api/experiences").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicatePositionConflictsButAnotherExperienceCanUseSamePosition() throws Exception {
        Experience first = experiences.saveAndFlush(new Experience("First", null, owner));
        Experience second = experiences.saveAndFlush(new Experience("Second", null, owner));
        chapters.saveAndFlush(new Chapter(first, "Existing", null, 1));
        Chapter movable = chapters.saveAndFlush(new Chapter(first, "Movable", null, 2));
        String root = "/api/experiences/" + first.getId() + "/chapters";
        String request = "{\"title\":\"New\",\"position\":1}";
        asOwner(post(root).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isConflict());
        asOwner(put(root + "/" + movable.getId()).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isConflict());
        asOwner(post("/api/experiences/" + second.getId() + "/chapters").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated());
        assertThatThrownBy(() -> chapters.saveAndFlush(new Chapter(first, "Duplicate", null, 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void invalidRequestsReturnFieldErrorsAndDoNotPersist() throws Exception {
        Experience experience = experiences.saveAndFlush(new Experience("Valid", null, owner));
        asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.title").exists());
        asOwner(post("/api/experiences/" + experience.getId() + "/chapters").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Valid\",\"position\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.position").exists());
        asOwner(post("/api/experiences/" + experience.getId() + "/characters").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.name").exists());
        assertThat(experiences.count()).isEqualTo(1);
        assertThat(chapters.count()).isZero();
        assertThat(characters.count()).isZero();
    }

    @Test
    void swaggerDocumentsEveryManagementOperationAndBearerAuthentication() throws Exception {
        JsonNode paths = body(mvc.perform(get("/api-docs")).andExpect(status().isOk())).get("paths");
        for (String collection : List.of("/api/experiences", "/api/experiences/{experienceId}/chapters",
                "/api/experiences/{experienceId}/characters")) {
            for (String method : List.of("get", "post")) {
                JsonNode operation = paths.get(collection).get(method);
                assertThat(operation.get("security").get(0).has("bearerAuth")).isTrue();
                assertThat(operation.get("responses").has(method.equals("post") ? "201" : "200")).isTrue();
                assertThat(operation.get("responses").has("401")).isTrue();
                assertThat(operation.get("responses").get("401").get("content").get("application/json")
                        .get("schema").get("$ref").asString()).endsWith("/ApiError");
                assertThat(operation.get("responses").get("400").get("content").get("application/problem+json")
                        .get("schema").get("$ref").asString()).endsWith("/ProblemDetail");
            }
            for (String method : List.of("get", "put", "delete")) {
                JsonNode operation = paths.get(collection + "/{id}").get(method);
                assertThat(operation.get("security").get(0).has("bearerAuth")).isTrue();
                assertThat(operation.get("responses").has(method.equals("delete") ? "204" : "200")).isTrue();
                assertThat(operation.get("responses").has("403")).isTrue();
                assertThat(operation.get("responses").has("404")).isTrue();
            }
        }
    }

    private ResultActions asOwner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
