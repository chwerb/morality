package com.morality.backend.storygraph;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceRepository;
import com.morality.backend.security.JwtService;
import com.morality.backend.story.BlockType;
import com.morality.backend.story.Choice;
import com.morality.backend.story.ChoiceRepository;
import com.morality.backend.story.Scene;
import com.morality.backend.story.SceneBlock;
import com.morality.backend.story.SceneBlockRepository;
import com.morality.backend.story.SceneRepository;
import com.morality.backend.story.SceneType;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StoryGraphIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired SceneRepository scenes;
    @Autowired SceneBlockRepository blocks;
    @Autowired ChoiceRepository choices;
    @Autowired StoryConfigurationRepository configurations;
    @Autowired JwtService jwt;

    private User owner;
    private Experience experience;
    private Chapter chapter;
    private String token;
    private String root;

    @BeforeEach
    void setUp() {
        owner = users.saveAndFlush(new User(UUID.randomUUID() + "@example.com", "Writer", "test-only"));
        experience = experiences.saveAndFlush(new Experience("Story", null, owner));
        chapter = chapters.saveAndFlush(new Chapter(experience, "Chapter", null, 1));
        token = jwt.issue(owner);
        root = "/api/experiences/" + experience.getId() + "/story-graph";
    }

    @Test
    void startScenePersistsAndCanBeClearedWithoutBlockingExperienceDeletion() throws Exception {
        Scene ending = saveScene(SceneType.ENDING, null);
        asOwner(get(root + "/start-scene")).andExpect(status().isOk()).andExpect(jsonPath("$.startSceneId").isEmpty());
        setStart(ending.getId()).andExpect(status().isOk()).andExpect(jsonPath("$.startSceneId").value(ending.getId().toString()));
        assertThat(configurations.findById(experience.getId())).isPresent();
        asOwner(get(root + "/start-scene")).andExpect(status().isOk()).andExpect(jsonPath("$.startSceneId").value(ending.getId().toString()));
        asOwner(put(root + "/start-scene").contentType(MediaType.APPLICATION_JSON).content("{\"startSceneId\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startSceneId").isEmpty());
        assertThat(configurations.findById(experience.getId())).isEmpty();
    }

    @Test
    void startCannotPointToAnotherOwnedExperienceOrMissingScene() throws Exception {
        Experience other = experiences.saveAndFlush(new Experience("Other story", null, owner));
        Chapter otherChapter = chapters.saveAndFlush(new Chapter(other, "Other chapter", null, 1));
        Scene foreign = scenes.saveAndFlush(new Scene(otherChapter, "Foreign", SceneType.ENDING, 0, 0, null, null));
        setStart(foreign.getId()).andExpect(status().isBadRequest());
        setStart(UUID.randomUUID()).andExpect(status().isBadRequest());
        assertThat(configurations.findById(experience.getId())).isEmpty();
    }

    @Test
    void graphReturnsCoordinatesAndOrderedBlocksChoicesAndReadiness() throws Exception {
        Scene decision = saveScene(SceneType.DECISION, null);
        Scene ending = saveScene(SceneType.ENDING, null);
        blocks.saveAndFlush(new SceneBlock(decision, BlockType.TEXT, 2, "Second", null, null, null));
        blocks.saveAndFlush(new SceneBlock(decision, BlockType.TITLE, 1, "First", null, null, null));
        choices.saveAndFlush(new Choice(decision, "Second", 2, ending));
        choices.saveAndFlush(new Choice(decision, "First", 1, ending));
        setStart(decision.getId()).andExpect(status().isOk());
        asOwner(get(root)).andExpect(status().isOk())
                .andExpect(jsonPath("$.experienceId").value(experience.getId().toString()))
                .andExpect(jsonPath("$.startSceneId").value(decision.getId().toString()))
                .andExpect(jsonPath("$.scenes.length()").value(2))
                .andExpect(jsonPath("$.scenes[0].positionX").value(100.5))
                .andExpect(jsonPath("$.blocks[0].content").value("First"))
                .andExpect(jsonPath("$.choices[0].label").value("First"));
        asOwner(post(root + "/validate")).andExpect(status().isOk())
                .andExpect(jsonPath("$.ready").value(true)).andExpect(jsonPath("$.issues").isEmpty());
    }

    @Test
    void incompleteDraftPersistsAndValidationReportsProblemsWithoutChangingIt() throws Exception {
        Scene decision = saveScene(SceneType.DECISION, null);
        Scene unreachable = saveScene(SceneType.ENDING, null);
        choices.saveAndFlush(new Choice(decision, "Not connected yet", 1, null));
        asOwner(post(root + "/validate")).andExpect(status().isOk()).andExpect(jsonPath("$.ready").value(false));
        setStart(decision.getId()).andExpect(status().isOk());
        JsonNode issues = json.readTree(asOwner(post(root + "/validate")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("issues");
        assertThat(issues.toString()).contains("DECISION_NEEDS_CHOICES", "MISSING_CHOICE_DESTINATION", "UNREACHABLE_SCENE", unreachable.getId().toString());
        assertThat(choices.findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(experience.getId())).hasSize(1);
        assertThat(scenes.findAllByChapter_Experience_IdOrderByIdAsc(experience.getId())).hasSize(2);
    }

    @Test
    void allGraphRoutesRequireAuthenticationAndOwnership() throws Exception {
        User other = users.saveAndFlush(new User(UUID.randomUUID() + "@example.com", "Other", "test-only"));
        for (MockHttpServletRequestBuilder attempt : List.of(get(root), get(root + "/start-scene"),
                post(root + "/validate"), put(root + "/start-scene").contentType(MediaType.APPLICATION_JSON).content("{\"startSceneId\":null}"))) {
            mvc.perform(attempt).andExpect(status().isUnauthorized());
            mvc.perform(attempt.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.issue(other))).andExpect(status().isForbidden());
        }
    }

    @Test
    void swaggerIncludesGraphSecurityAndReadinessContract() throws Exception {
        JsonNode paths = json.readTree(mvc.perform(get("/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("paths");
        String path = "/api/experiences/{experienceId}/story-graph";
        for (String suffix : List.of("", "/start-scene", "/validate")) {
            JsonNode operation = paths.get(path + suffix).get(suffix.equals("/validate") ? "post" : "get");
            assertThat(operation.get("security").get(0).has("bearerAuth")).isTrue();
            assertThat(operation.get("responses").has("200")).isTrue();
            assertThat(operation.get("responses").has("401")).isTrue();
            assertThat(operation.get("responses").has("403")).isTrue();
        }
        assertThat(paths.get(path + "/start-scene").get("put").get("responses").has("400")).isTrue();
    }

    private Scene saveScene(SceneType type, Scene next) {
        return scenes.saveAndFlush(new Scene(chapter, type.name(), type, 100.5, -42.25, next, null));
    }

    private ResultActions setStart(UUID id) throws Exception {
        return asOwner(put(root + "/start-scene").contentType(MediaType.APPLICATION_JSON)
                .content("{\"startSceneId\":\"" + id + "\"}"));
    }

    private ResultActions asOwner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
