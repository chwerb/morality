package com.morality.backend.media;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceRepository;
import com.morality.backend.security.JwtService;
import com.morality.backend.story.BlockType;
import com.morality.backend.story.Scene;
import com.morality.backend.story.SceneBlock;
import com.morality.backend.story.SceneBlockRepository;
import com.morality.backend.story.SceneRepository;
import com.morality.backend.story.SceneType;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:media-integration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false",
        "JWT_SECRET=${random.value}${random.value}"
})
@AutoConfigureMockMvc
class MediaIntegrationTest {
    @TempDir static Path directory;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired MediaAssetRepository media;
    @Autowired ChapterRepository chapters;
    @Autowired SceneRepository scenes;
    @Autowired SceneBlockRepository blocks;
    @Autowired JwtService jwt;
    private String token;
    private String otherToken;
    private String root;
    private Experience experience;

    @DynamicPropertySource
    static void mediaProperties(DynamicPropertyRegistry registry) {
        registry.add("app.media.storage-root", () -> directory.toString());
    }

    @BeforeEach
    void setup() {
        String suffix = UUID.randomUUID().toString();
        User owner = users.saveAndFlush(new User("media-" + suffix + "@example.com", "Owner", "test"));
        User other = users.saveAndFlush(new User("media-other-" + suffix + "@example.com", "Other", "test"));
        token = jwt.issue(owner);
        otherToken = jwt.issue(other);
        experience = experiences.saveAndFlush(new Experience("Media story", null, owner));
        root = "/api/experiences/" + experience.getId() + "/media";
    }

    @Test
    void authenticatedUploadMetadataReadDownloadAndDeletePersistBytesSafely() throws Exception {
        byte[] bytes = MediaStorageTest.png();
        String uploaded = mvc.perform(multipart(root).file(new MockMultipartFile("file", "../../image.png", "text/html", bytes))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated()).andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.originalFilename").value("image.png"))
                .andExpect(jsonPath("$.storageKey").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        var metadata = json.readTree(uploaded);
        String id = metadata.get("id").asString();
        String contentUrl = metadata.get("contentUrl").asString();
        assertThat(media.findById(UUID.fromString(id))).isPresent();
        mvc.perform(get(root).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get(root + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.size").value(bytes.length));
        mvc.perform(get(contentUrl).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().bytes(bytes));
        for (String url : new String[] {root, root + "/" + id, contentUrl}) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
            mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)).andExpect(status().isForbidden());
        }
        mvc.perform(delete(root + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());
        mvc.perform(delete(root + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(media.findById(UUID.fromString(id))).isEmpty();
        mvc.perform(get(contentUrl).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsSpoofedSvgMissingFilesAndWrongParentWithoutCreatingMetadata() throws Exception {
        long before = media.count();
        mvc.perform(multipart(root).file(new MockMultipartFile("file", "photo.png", "image/png", "<svg/>".getBytes()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(multipart(root).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)).andExpect(status().isBadRequest());
        mvc.perform(multipart(root).file(new MockMultipartFile("file", "photo.png", "image/png", MediaStorageTest.png()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());
        assertThat(media.count()).isEqualTo(before);
    }

    @Test
    void referencedImageCannotBeDeletedAndRemainsDownloadableUntilItsBlockIsRemoved() throws Exception {
        byte[] bytes = MediaStorageTest.png();
        var uploaded = json.readTree(mvc.perform(multipart(root)
                        .file(new MockMultipartFile("file", "portrait.png", "image/png", bytes))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        UUID assetId = UUID.fromString(uploaded.get("id").asString());
        String contentUrl = uploaded.get("contentUrl").asString();
        MediaAsset asset = media.findById(assetId).orElseThrow();
        Path storedFile = directory.resolve(asset.getStorageKey());
        Chapter chapter = chapters.saveAndFlush(new Chapter(experience, "Arrival", null, 1));
        Scene scene = scenes.saveAndFlush(new Scene(chapter, "Portrait", SceneType.NARRATIVE, 0, 0, null, null));
        SceneBlock block = blocks.saveAndFlush(new SceneBlock(scene, BlockType.IMAGE, 1,
                "Portrait of Mira", null, asset, null));

        mvc.perform(delete(root + "/" + assetId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict()).andExpect(content().contentType("application/problem+json"));
        assertThat(media.findById(assetId)).isPresent();
        assertThat(Files.readAllBytes(storedFile)).containsExactly(bytes);
        mvc.perform(get(contentUrl).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().bytes(bytes));

        blocks.deleteById(block.getId());
        blocks.flush();
        mvc.perform(delete(root + "/" + assetId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(media.findById(assetId)).isEmpty();
        assertThat(Files.exists(storedFile)).isFalse();
    }

    @Test
    void experienceWithOnlyUploadedMediaCannotBeDeletedOrLoseItsImage() throws Exception {
        byte[] bytes = MediaStorageTest.png();
        var uploaded = json.readTree(mvc.perform(multipart(root)
                        .file(new MockMultipartFile("file", "cover.png", "image/png", bytes))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertThat(chapters.existsByExperience_Id(experience.getId())).isFalse();

        mvc.perform(delete("/api/experiences/" + experience.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict());
        assertThat(experiences.findById(experience.getId())).isPresent();
        mvc.perform(get(uploaded.get("contentUrl").asString()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().bytes(bytes));

        mvc.perform(delete(root + "/" + uploaded.get("id").asString()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/experiences/" + experience.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void documentsMultipartAndAuthenticatedContentInSwagger() throws Exception {
        var paths = json.readTree(mvc.perform(get("/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("paths");
        var upload = paths.get("/api/experiences/{experienceId}/media").get("post");
        assertThat(upload.get("requestBody").get("content").has("multipart/form-data")).isTrue();
        assertThat(upload.get("responses").has("415")).isTrue();
        assertThat(upload.get("responses").get("400").get("content").has("application/problem+json")).isTrue();
        assertThat(upload.get("responses").get("401").get("content").has("application/json")).isTrue();
        assertThat(upload.get("responses").get("415").get("content").get("application/problem+json")
                .get("schema").get("$ref").asString()).endsWith("/ProblemDetail");
        assertThat(paths.get("/api/experiences/{experienceId}/media/{id}/content").get("get")
                .get("security").get(0).has("bearerAuth")).isTrue();
        assertThat(paths.get("/api/experiences/{experienceId}/media/{id}/content").get("get")
                .get("responses").get("404").get("content").has("application/problem+json")).isTrue();
    }
}
