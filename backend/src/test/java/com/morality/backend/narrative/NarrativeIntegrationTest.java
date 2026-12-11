package com.morality.backend.narrative;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceRepository;
import com.morality.backend.security.JwtService;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class NarrativeIntegrationTest {
    private static final String SESSIONS = "/api/narrative/sessions";
    private static final String PG_URL = System.getenv("NARRATIVE_TEST_PG_URL");

    @TempDir static Path mediaDirectory;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate database;

    private UUID experienceId;
    private UUID chapterId;
    private String author;
    private String reader;
    private String otherReader;
    private String draft;

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry properties) {
        properties.add("app.media.storage-root", () -> mediaDirectory.toString());
        if (PG_URL != null) {
            properties.add("spring.datasource.url", () -> PG_URL);
            properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
            properties.add("spring.datasource.username", () -> System.getenv("NARRATIVE_TEST_PG_USER"));
            properties.add("spring.datasource.password", () -> System.getenv("NARRATIVE_TEST_PG_PASSWORD"));
            properties.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        }
    }

    @BeforeEach
    void fixture() throws Exception {
        if (PG_URL != null) {
            for (String migration : new String[]{"V003__publish_story_versions.sql", "V004__narrative_sessions.sql"}) {
                database.execute(new ClassPathResource("db/migration/manual/" + migration)
                        .getContentAsString(StandardCharsets.UTF_8));
            }
        }
        User writer = account();
        author = jwt.issue(writer);
        reader = jwt.issue(account());
        otherReader = jwt.issue(account());
        Experience experience = experiences.saveAndFlush(new Experience("The Crossing", "Secret synopsis", writer));
        experienceId = experience.getId();
        chapterId = chapters.saveAndFlush(new Chapter(experience, "Chapter", null, 1)).getId();
        draft = "/api/experiences/" + experienceId;
    }

    @Test
    void branchingAndCyclesRecordEachVisitAndDecisionBeforeCompleting() throws Exception {
        String ending = scene("ENDING", "Hidden ending", null);
        String decision = scene("DECISION", "Crossroads", null);
        String reflection = scene("REFLECTION", "A moment to reflect", ending);
        String opening = scene("NARRATIVE", "Opening", decision);
        String revisit = choice(decision, opening, 2);
        String finish = choice(decision, reflection, 1);
        publish(opening);

        JsonNode started = begin();
        assertThat(started.toString()).doesNotContain(ending, decision, reflection, "Secret synopsis");
        String id = started.path("sessionId").asString();
        String attempt = SESSIONS + "/" + id;
        advance(attempt, 1, opening, finish).andExpect(status().isBadRequest());
        advance(attempt, 1, opening, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.scene.choices[0].id").value(finish))
                .andExpect(jsonPath("$.scene.choices[0].destinationSceneId").doesNotExist())
                .andExpect(jsonPath("$.scene.canContinue").value(false));
        advance(attempt, 2, decision, null).andExpect(status().isBadRequest());
        advance(attempt, 2, decision, UUID.randomUUID().toString()).andExpect(status().isBadRequest());
        advance(attempt, 2, opening, revisit).andExpect(status().isConflict());
        advance(attempt, 2, decision, revisit).andExpect(status().isOk())
                .andExpect(jsonPath("$.visitNumber").value(3)).andExpect(jsonPath("$.scene.id").value(opening));
        advance(attempt, 1, opening, null).andExpect(status().isConflict());
        advance(attempt, 3, opening, null).andExpect(status().isOk());
        advance(attempt, 2, decision, revisit).andExpect(status().isConflict());
        advance(attempt, 4, decision, finish).andExpect(status().isOk())
                .andExpect(jsonPath("$.scene.type").value("REFLECTION"));
        advance(attempt, 5, reflection, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").isString()).andExpect(jsonPath("$.scene.id").value(ending));
        advance(attempt, 6, ending, null).andExpect(status().isConflict());
        as(reader, get(attempt)).andExpect(status().isOk()).andExpect(jsonPath("$.visitNumber").value(6));

        assertThat(database.queryForList("""
                select scene_id from narrative_scene_visits where session_id = ? order by visit_number
                """, UUID.class, UUID.fromString(id))).extracting(UUID::toString)
                .containsExactly(opening, decision, opening, decision, reflection, ending);
        assertThat(database.queryForList("""
                select choice_id from narrative_scene_visits where session_id = ? and decided_at is not null
                order by visit_number
                """, UUID.class, UUID.fromString(id))).extracting(UUID::toString).containsExactly(revisit, finish);
    }

    @Test
    void onlyAuthenticatedOwnersCanReadOrMutateAttempts() throws Exception {
        mvc.perform(get(SESSIONS)).andExpect(status().isUnauthorized());
        as(reader, request(SESSIONS, Map.of("experienceId", experienceId))).andExpect(status().isNotFound());
        as(reader, request(SESSIONS, Map.of())).andExpect(status().isBadRequest());
        String ending = scene("ENDING", "Conclusion", null);
        publish(ending);
        JsonNode started = begin();
        String id = started.path("sessionId").asString();
        String attempt = SESSIONS + "/" + id;
        assertThat(started.path("status").asString()).isEqualTo("COMPLETED");
        as(otherReader, get(attempt)).andExpect(status().isNotFound());
        as(otherReader, post(attempt + "/restart")).andExpect(status().isNotFound());
        as(otherReader, request(attempt + "/advance", new NarrativeDtos.AdvanceRequest(1L, UUID.fromString(ending), null)))
                .andExpect(status().isNotFound());
        as(otherReader, get(attempt + "/media/" + UUID.randomUUID() + "/content")).andExpect(status().isNotFound());
        as(otherReader, get(SESSIONS)).andExpect(status().isOk()).andExpect(content().json("[]"));
        as(reader, get(SESSIONS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].sessionId").value(id))
                .andExpect(jsonPath("$[0].scene").doesNotExist());
    }

    @Test
    void resumeAndRestartUsePinnedVersionAndOnlyCurrentSceneMedia() throws Exception {
        String ending = scene("ENDING", "Conclusion", null);
        String opening = scene("NARRATIVE", "Opening", ending);
        byte[] image = png();
        String firstMedia = upload(image);
        String hiddenMedia = upload(image);
        String blocks = draft + "/scenes/" + opening + "/blocks";
        String firstBlock = addImage(blocks, firstMedia);
        addImage(draft + "/scenes/" + ending + "/blocks", hiddenMedia);
        String v1 = publish(opening);
        String id = begin().path("sessionId").asString();
        String attempt = SESSIONS + "/" + id;
        as(reader, get(mediaPath(attempt, hiddenMedia))).andExpect(status().isNotFound());
        as(otherReader, get(mediaPath(attempt, firstMedia))).andExpect(status().isNotFound());
        mvc.perform(get(mediaPath(attempt, firstMedia))).andExpect(status().isUnauthorized());

        as(author, delete(blocks + "/" + firstBlock)).andExpect(status().isNoContent());
        String newMedia = upload(image);
        addImage(blocks, newMedia);
        String v2 = publish(opening);
        assertThat(begin().path("versionId").asString()).isEqualTo(v2);
        as(reader, get(attempt)).andExpect(status().isOk()).andExpect(jsonPath("$.versionId").value(v1))
                .andExpect(jsonPath("$.scene.blocks[0].mediaAssetId").value(firstMedia));
        as(reader, get(mediaPath(attempt, firstMedia))).andExpect(status().isOk()).andExpect(content().bytes(image));
        as(reader, get(mediaPath(attempt, newMedia))).andExpect(status().isNotFound());
        advance(attempt, 1, opening, null).andExpect(status().isOk());
        as(reader, get(mediaPath(attempt, hiddenMedia))).andExpect(status().isOk()).andExpect(content().bytes(image));
        as(reader, get(mediaPath(attempt, firstMedia))).andExpect(status().isNotFound());

        JsonNode restarted = body(as(reader, post(attempt + "/restart")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionId").value(v1)).andExpect(jsonPath("$.scene.id").value(opening))
                .andExpect(jsonPath("$.visitNumber").value(1)).andExpect(jsonPath("$.status").value("IN_PROGRESS")));
        assertThat(restarted.path("sessionId").asString()).isNotEqualTo(id);
        as(reader, get(attempt)).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void simultaneousDuplicateChoiceCommitsExactlyOneTransition() throws Exception {
        String ending = scene("ENDING", "Left ending", null);
        String alternative = scene("ENDING", "Right ending", null);
        String decision = scene("DECISION", "Crossroads", null);
        String pick = choice(decision, ending, 1);
        String otherPick = choice(decision, alternative, 2);
        publish(decision);
        UUID id = UUID.fromString(begin().path("sessionId").asString());
        String attempt = SESSIONS + "/" + id;
        CyclicBarrier gate = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return advance(attempt, 1, decision, pick).andReturn().getResponse().getStatus();
            });
            var duplicate = executor.submit(() -> {
                gate.await(5, TimeUnit.SECONDS);
                return advance(attempt, 1, decision, pick).andReturn().getResponse().getStatus();
            });
            assertThat(new int[]{first.get(10, TimeUnit.SECONDS), duplicate.get(10, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(200, 409);
        }
        advance(attempt, 1, decision, otherPick).andExpect(status().isConflict());
        as(reader, get(attempt)).andExpect(jsonPath("$.scene.id").value(ending));
        assertThat(database.queryForList("""
                select choice_id from narrative_scene_visits where session_id = ? order by visit_number
                """, UUID.class, id)).containsExactly(UUID.fromString(pick), null);
    }

    @Test
    void swaggerDocumentsProtectedNarrativeEndpoints() throws Exception {
        JsonNode paths = body(mvc.perform(get("/api-docs")).andExpect(status().isOk())).path("paths");
        for (String suffix : new String[]{"", "/{sessionId}", "/{sessionId}/advance", "/{sessionId}/restart",
                "/{sessionId}/media/{mediaId}/content"}) {
            JsonNode path = paths.path(SESSIONS + suffix);
            assertThat(path.isObject()).isTrue();
            for (JsonNode operation : path) {
                assertThat(operation.path("security").path(0).has("bearerAuth")).isTrue();
            }
        }
    }

    private String scene(String type, String title, String nextSceneId) throws Exception {
        return create(draft + "/scenes", new com.morality.backend.story.StoryDtos.SceneRequest(chapterId, title,
                com.morality.backend.story.SceneType.valueOf(type), 0.0, 0.0,
                nextSceneId == null ? null : UUID.fromString(nextSceneId), null));
    }

    private String choice(String sceneId, String destination, int position) throws Exception {
        return create(draft + "/scenes/" + sceneId + "/choices",
                Map.of("label", "Option " + position, "position", position, "destinationSceneId", destination));
    }

    private String publish(String start) throws Exception {
        as(author, put(draft + "/story-graph/start-scene").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("startSceneId", start)))).andExpect(status().isOk());
        return body(as(author, post(draft + "/publication")).andExpect(status().isCreated()))
                .path("versionId").asString();
    }

    private JsonNode begin() throws Exception {
        return body(as(reader, request(SESSIONS, Map.of("experienceId", experienceId))).andExpect(status().isCreated())
                .andExpect(header().exists("Location")));
    }

    private ResultActions advance(String attempt, long visit, String sceneId, String choiceId) throws Exception {
        return as(reader, request(attempt + "/advance", new NarrativeDtos.AdvanceRequest(
                visit, UUID.fromString(sceneId), choiceId == null ? null : UUID.fromString(choiceId))));
    }

    private String upload(byte[] image) throws Exception {
        return body(as(author, multipart(draft + "/media")
                .file(new MockMultipartFile("file", "scene.png", "image/png", image))).andExpect(status().isCreated()))
                .path("id").asString();
    }

    private String addImage(String blocks, String mediaId) throws Exception {
        return create(blocks, Map.of("type", "IMAGE", "position", 1, "mediaAssetId", mediaId));
    }

    private String create(String path, Object input) throws Exception {
        return body(as(author, request(path, input)).andExpect(status().isCreated())).path("id").asString();
    }

    private AbstractMockHttpServletRequestBuilder<?> request(String path, Object input) {
        return post(path).contentType(APPLICATION_JSON).content(json.writeValueAsString(input));
    }

    private ResultActions as(String token, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private User account() {
        return users.saveAndFlush(new User(UUID.randomUUID() + "@example.com", "Participant", "test-only-hash"));
    }

    private String mediaPath(String attempt, String mediaId) {
        return attempt + "/media/" + mediaId + "/content";
    }

    private byte[] png() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), "png", output);
        return output.toByteArray();
    }
}
