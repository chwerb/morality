package com.morality.backend.publication;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PublicationIntegrationTest {
    private static final String PG_URL = System.getenv("PUBLISHING_TEST_PG_URL");
    private static final String PUBLIC = "/api/public/experiences";

    @TempDir static Path mediaDirectory;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate database;
    @Autowired TransactionTemplate transaction;

    private Experience experience;
    private Chapter chapter;
    private String token;
    private String draft;
    private String publicDetails;

    @DynamicPropertySource
    static void databaseAndStorage(DynamicPropertyRegistry properties) {
        properties.add("app.media.storage-root", () -> mediaDirectory.toString());
        // Opt in only against a disposable database. Update mode also exercises the manual migration.
        if (PG_URL != null) {
            properties.add("spring.datasource.url", () -> PG_URL);
            properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
            properties.add("spring.datasource.username", () -> System.getenv("PUBLISHING_TEST_PG_USER"));
            properties.add("spring.datasource.password", () -> System.getenv("PUBLISHING_TEST_PG_PASSWORD"));
            properties.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        }
    }

    @BeforeEach
    void fixture() throws Exception {
        if (PG_URL != null) {
            database.execute(new ClassPathResource("db/migration/manual/V003__publish_story_versions.sql")
                    .getContentAsString(StandardCharsets.UTF_8));
        }
        User owner = writer();
        token = jwt.issue(owner);
        experience = new Experience("The Crossing", "Private revelation", owner);
        experience.updateMetadata("A public synopsis", "Justice", 12);
        experience = experiences.saveAndFlush(experience);
        chapter = chapters.saveAndFlush(new Chapter(experience, "Arrival", "Private chapter", 1));
        draft = "/api/experiences/" + experience.getId();
        publicDetails = PUBLIC + "/" + experience.getId();
    }

    @Test
    void invalidDraftAndNonOwnersCannotPublishOrReadPrivateData() throws Exception {
        mvc.perform(post(draft + "/publication")).andExpect(status().isUnauthorized());
        mvc.perform(get(draft + "/story-graph")).andExpect(status().isUnauthorized());
        String otherToken = jwt.issue(writer());
        mvc.perform(post(draft + "/publication").header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());
        mvc.perform(get(draft + "/publication").header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        String decision = scene("DECISION", "Missing choices", null);
        start(decision);
        JsonNode validation = body(owner(post(draft + "/story-graph/validate")).andExpect(status().isOk()));
        JsonNode rejected = body(owner(post(draft + "/publication")).andExpect(status().is(422))
                .andExpect(jsonPath("$.issues[*].code", hasItem("DECISION_NEEDS_CHOICES"))));
        assertThat(rejected).isEqualTo(validation);
        owner(get(draft + "/publication")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.latestVersion").doesNotExist());
        mvc.perform(get(publicDetails)).andExpect(status().isNotFound());
        mvc.perform(get(PUBLIC)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]", experience.getId()).isEmpty());
        assertThat(versionCount()).isZero();
    }

    @Test
    void releaseFreezesGraphAndCatalogueAndRetainsOldMediaAcrossDraftChanges() throws Exception {
        String ending = scene("ENDING", "Hidden ending", null);
        String decision = scene("DECISION", "Hidden choice scene", null);
        String opening = scene("NARRATIVE", "Opening", decision);
        start(opening);
        String character = create(draft + "/characters", """
                {"name":"Mira","role":"PROTAGONIST"}
                """);
        String choices = draft + "/scenes/" + decision + "/choices";
        String firstChoice = create(choices, """
                {"label":"Stay","position":1,"destinationSceneId":"%s"}
                """.formatted(ending));
        create(choices, """
                {"label":"Go","position":2,"destinationSceneId":"%s"}
                """.formatted(ending));

        byte[] png = png();
        String usedMedia = upload(png);
        String privateMedia = upload(png);
        String blocks = draft + "/scenes/" + opening + "/blocks";
        String image = create(blocks, """
                {"type":"IMAGE","position":1,"mediaAssetId":"%s"}
                """.formatted(usedMedia));
        create(blocks, """
                {"type":"DIALOGUE","position":2,"characterId":"%s","content":"Secret dialogue","appearance":{"fontSize":24}}
                """.formatted(character));

        mvc.perform(get(publicMedia(publicDetails, usedMedia))).andExpect(status().isNotFound());
        String firstVersion = publish(1);
        String originalSnapshot = snapshot(firstVersion);
        JsonNode saved = json.readTree(originalSnapshot);
        assertThat(saved.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(saved.at("/metadata/description").asString()).isEqualTo("Private revelation");
        assertThat(saved.at("/chapters/0/title").asString()).isEqualTo("Arrival");
        assertThat(saved.at("/characters/0/name").asString()).isEqualTo("Mira");
        assertThat(saved.at("/graph/startSceneId").asString()).isEqualTo(opening);
        assertThat(saved.at("/graph/blocks/1/appearance/fontSize").asInt()).isEqualTo(24);
        assertThat(saved.at("/graph/choices/0/destinationSceneId").asString()).isEqualTo(ending);
        assertThat(originalSnapshot).contains(decision, "Hidden ending", usedMedia);
        owner(get(draft)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        owner(get(draft + "/publication")).andExpect(status().isOk())
                .andExpect(jsonPath("$.latestVersion.versionId").value(firstVersion));
        assertCatalogue(firstVersion, "The Crossing");

        mvc.perform(get(publicMedia(publicDetails, usedMedia))).andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(png));
        mvc.perform(get(publicMedia(publicDetails, privateMedia))).andExpect(status().isNotFound());
        mvc.perform(get(publicMedia(PUBLIC + "/" + UUID.randomUUID(), usedMedia))).andExpect(status().isNotFound());
        mvc.perform(get(draft + "/media/" + privateMedia + "/content")).andExpect(status().isUnauthorized());

        owner(put(draft).contentType(APPLICATION_JSON).content("{\"title\":\"Second release\",\"status\":\"DRAFT\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        owner(delete(blocks + "/" + image)).andExpect(status().isNoContent());
        owner(delete(draft + "/media/" + usedMedia)).andExpect(status().isConflict());
        owner(put(choices + "/" + firstChoice).contentType(APPLICATION_JSON).content("""
                {"label":"Revised choice","position":1,"destinationSceneId":"%s"}
                """.formatted(ending))).andExpect(status().isOk());
        owner(delete(draft)).andExpect(status().isConflict());
        assertCatalogue(firstVersion, "The Crossing");

        String secondVersion = publish(2);
        assertThat(secondVersion).isNotEqualTo(firstVersion);
        assertCatalogue(secondVersion, "Second release");
        assertThat(snapshot(firstVersion)).isEqualTo(originalSnapshot);
        assertThat(snapshot(secondVersion)).contains("Revised choice").doesNotContain(usedMedia);
        mvc.perform(get(publicMedia(publicDetails, usedMedia))).andExpect(status().isOk())
                .andExpect(content().bytes(png));

        if (PG_URL != null) {
            assertThatThrownBy(() -> database.update("update published_story_versions set snapshot = 'changed' where id = ?",
                    UUID.fromString(firstVersion))).isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> database.update("delete from published_story_media where version_id = ?",
                    UUID.fromString(firstVersion))).isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> database.update("update media_assets set storage_key = 'changed' where id = ?",
                    UUID.fromString(usedMedia))).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(snapshot(firstVersion)).isEqualTo(originalSnapshot);
        }
    }

    @Test
    void rollingBackPublicationLeavesDraftStatusAndNoPublicRelease() throws Exception {
        start(scene("ENDING", "Conclusion", null));
        transaction.executeWithoutResult(status -> {
            try {
                publish(1);
            } catch (Exception exception) {
                throw new AssertionError(exception);
            }
            status.setRollbackOnly();
        });

        owner(get(draft)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DRAFT"));
        mvc.perform(get(publicDetails)).andExpect(status().isNotFound());
        assertThat(versionCount()).isZero();
        publish(1);
    }

    @Test
    void concurrentPublishRequestsAllocateDifferentSequentialVersions() throws Exception {
        start(scene("ENDING", "Conclusion", null));
        CyclicBarrier startTogether = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit(() -> {
                startTogether.await(5, TimeUnit.SECONDS);
                return body(owner(post(draft + "/publication")).andExpect(status().isCreated()));
            });
            var two = executor.submit(() -> {
                startTogether.await(5, TimeUnit.SECONDS);
                return body(owner(post(draft + "/publication")).andExpect(status().isCreated()));
            });
            JsonNode first = one.get(10, TimeUnit.SECONDS);
            JsonNode second = two.get(10, TimeUnit.SECONDS);
            assertThat(first.path("versionId")).isNotEqualTo(second.path("versionId"));
            assertThat(new int[]{first.path("versionNumber").asInt(), second.path("versionNumber").asInt()})
                    .containsExactlyInAnyOrder(1, 2);
        }
        assertThat(versionCount()).isEqualTo(2);
    }

    @Test
    void publishWaitsForOngoingDraftEditAndRevalidatesAfterCommit() throws Exception {
        start(scene("ENDING", "Conclusion", null));
        owner(post(draft + "/story-graph/validate")).andExpect(jsonPath("$.ready").value(true));

        CountDownLatch publishing = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var result = transaction.execute(status -> {
                // The HTTP edit participates in this transaction, retaining its experience lock until commit.
                try {
                    start(null);
                    var pending = executor.submit(() -> {
                        publishing.countDown();
                        return owner(post(draft + "/publication")).andReturn().getResponse().getStatus();
                    });
                    assertThat(publishing.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThatThrownBy(() -> pending.get(250, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                    return pending;
                } catch (Exception exception) {
                    throw new AssertionError(exception);
                }
            });
            assertThat(result.get(10, TimeUnit.SECONDS)).isEqualTo(422);
        }
        assertThat(versionCount()).isZero();
    }

    @Test
    void swaggerDocumentsWriterAndPublicRoutes() throws Exception {
        JsonNode paths = body(mvc.perform(get("/api-docs")).andExpect(status().isOk())).path("paths");
        JsonNode publishResponses = paths.path("/api/experiences/{experienceId}/publication").path("post").path("responses");
        assertThat(publishResponses.path("422").path("content").path("application/json")
                .path("schema").path("$ref").asString()).endsWith("/ValidationResponse");
        assertThat(publishResponses.path("409").path("content").path("application/problem+json")
                .path("schema").path("$ref").asString()).endsWith("/ProblemDetail");
        assertThat(paths.path(PUBLIC + "/{experienceId}").path("get").has("security")).isFalse();
        assertThat(paths.path(PUBLIC + "/{experienceId}/media/{mediaId}/content").path("get").has("responses")).isTrue();
    }

    private String publish(int versionNumber) throws Exception {
        return body(owner(post(draft + "/publication")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionNumber").value(versionNumber))
                .andExpect(jsonPath("$.publishedAt").isString())).path("versionId").asString();
    }

    private void assertCatalogue(String versionId, String title) throws Exception {
        JsonNode details = body(mvc.perform(get(publicDetails)).andExpect(status().isOk()));
        assertThat(details.size()).isEqualTo(8);
        assertThat(details.path("title").asString()).isEqualTo(title);
        assertThat(details.path("versionId").asString()).isEqualTo(versionId);
        assertThat(details.path("summary").asString()).isEqualTo("A public synopsis");
        assertThat(details.path("theme").asString()).isEqualTo("Justice");
        assertThat(details.path("estimatedMinutes").asInt()).isEqualTo(12);
        mvc.perform(get(PUBLIC)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].versionId", experience.getId()).value(versionId));
    }

    private int versionCount() {
        return database.queryForObject("select count(*) from published_story_versions where experience_id = ?",
                Integer.class, experience.getId());
    }

    private String snapshot(String versionId) {
        return database.queryForObject("select snapshot from published_story_versions where id = ?",
                String.class, UUID.fromString(versionId));
    }

    private String scene(String type, String title, String next) throws Exception {
        return create(draft + "/scenes", """
                {"chapterId":"%s","title":"%s","type":"%s","positionX":0,"positionY":0,"nextSceneId":%s}
                """.formatted(chapter.getId(), title, type, json.writeValueAsString(next)));
    }

    private void start(String id) throws Exception {
        owner(put(draft + "/story-graph/start-scene").contentType(APPLICATION_JSON)
                .content("{\"startSceneId\":" + json.writeValueAsString(id) + "}")).andExpect(status().isOk());
    }

    private String create(String path, String input) throws Exception {
        return body(owner(post(path).contentType(APPLICATION_JSON).content(input))
                .andExpect(status().isCreated())).path("id").asString();
    }

    private String upload(byte[] image) throws Exception {
        return body(owner(multipart(draft + "/media").file(new MockMultipartFile("file", "scene.png", "image/png", image)))
                .andExpect(status().isCreated())).path("id").asString();
    }

    private static byte[] png() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), "png", output);
        return output.toByteArray();
    }

    private String publicMedia(String parent, String id) {
        return parent + "/media/" + id + "/content";
    }

    private User writer() {
        return users.saveAndFlush(new User(UUID.randomUUID() + "@example.com", "Writer", "test-only-hash"));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private ResultActions owner(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
