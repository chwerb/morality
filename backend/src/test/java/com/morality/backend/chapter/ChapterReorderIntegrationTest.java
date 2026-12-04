package com.morality.backend.chapter;

import com.morality.backend.character.CharacterRepository;
import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceRepository;
import com.morality.backend.security.JwtService;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ChapterReorderIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired CharacterRepository characters;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;

    private Experience experience;
    private Chapter first;
    private Chapter second;
    private String token;
    private String otherToken;
    private String path;

    @BeforeEach
    void setUp() {
        chapters.deleteAll();
        characters.deleteAll();
        experiences.deleteAll();
        users.deleteAll();
        User owner = users.saveAndFlush(new User("reorder@example.com", "Owner", "test-hash"));
        User other = users.saveAndFlush(new User("other-reorder@example.com", "Other", "test-hash"));
        token = jwt.issue(owner);
        otherToken = jwt.issue(other);
        experience = experiences.saveAndFlush(new Experience("Crossing", null, owner));
        first = chapters.saveAndFlush(new Chapter(experience, "Arrival", "Original first", 1));
        second = chapters.saveAndFlush(new Chapter(experience, "Departure", "Original second", 2));
        path = "/api/experiences/" + experience.getId() + "/chapters/reorder";
    }

    @Test
    void swapsPositionsWithImmediateUniqueConstraintAndPersistsWholeOrder() throws Exception {
        reorder(ids(second.getId(), first.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(second.getId().toString()))
                .andExpect(jsonPath("$[0].position").value(1))
                .andExpect(jsonPath("$[1].id").value(first.getId().toString()))
                .andExpect(jsonPath("$[1].position").value(2))
                .andExpect(jsonPath("$[0].sceneCount").isEmpty());
        assertThat(chapters.findAllByExperience_IdOrderByPositionAsc(experience.getId()))
                .extracting(Chapter::getId).containsExactly(second.getId(), first.getId());
        assertThat(chapters.findById(first.getId()).orElseThrow().getDescription()).isEqualTo("Original first");
        // Sending the same order again is safe.
        reorder(ids(second.getId(), first.getId())).andExpect(status().isOk());
    }

    @Test
    void invalidMembershipNeverPartiallyChangesPositions() throws Exception {
        Experience other = experiences.saveAndFlush(new Experience("Other experience", null, experience.getOwner()));
        Chapter foreign = chapters.saveAndFlush(new Chapter(other, "Foreign", null, 1));
        for (String body : List.of(ids(first.getId()), ids(first.getId(), first.getId()),
                ids(first.getId(), foreign.getId()), ids(first.getId(), UUID.randomUUID()),
                "{\"chapterIds\":[null]}", "{\"chapterIds\":[]}", "{}", "{\"chapterIds\":null}")) {
            reorder(body).andExpect(status().isBadRequest());
            assertOriginalOrder();
        }
    }

    @Test
    void failureAfterStagingRollsBackBothPhases() throws Exception {
        // This constraint permits the original values and temporary negative staging,
        // but rejects the final move of first to position 2 after the first flush.
        jdbc.execute("ALTER TABLE chapters ADD CONSTRAINT reorder_failure CHECK (id <> '"
                + first.getId() + "' OR chapter_position <> 2)");
        try {
            reorder(ids(second.getId(), first.getId())).andExpect(status().isConflict());
            assertOriginalOrder();
            assertThat(chapters.findAllByExperience_IdOrderByPositionAsc(experience.getId()))
                    .extracting(Chapter::getPosition).containsExactly(1, 2);
        } finally {
            jdbc.execute("ALTER TABLE chapters DROP CONSTRAINT reorder_failure");
        }
    }

    @Test
    void reorderWaitsForConcurrentChapterCreationAndRejectsStaleMembership() throws Exception {
        AtomicReference<Future<Integer>> response = new AtomicReference<>();
        CountDownLatch started = new CountDownLatch(1);
        try (var worker = Executors.newSingleThreadExecutor()) {
            new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
                // Simulate a chapter creation holding the same parent write lock as ChapterService.
                jdbc.queryForObject("SELECT id FROM experiences WHERE id = ? FOR UPDATE", UUID.class, experience.getId());
                response.set(worker.submit(() -> {
                    started.countDown();
                    return reorder(ids(second.getId(), first.getId())).andReturn().getResponse().getStatus();
                }));
                try {
                    assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(exception);
                }
                assertThatThrownBy(() -> response.get().get(200, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
                chapters.saveAndFlush(new Chapter(experience, "Created concurrently", null, 3));
            });
            assertThat(response.get().get(10, TimeUnit.SECONDS)).isEqualTo(400);
        }
        assertThat(chapters.findAllByExperience_IdOrderByPositionAsc(experience.getId()))
                .extracting(Chapter::getPosition).containsExactly(1, 2, 3);
        assertThat(chapters.findById(first.getId()).orElseThrow().getPosition()).isEqualTo(1);
        assertThat(chapters.findById(second.getId()).orElseThrow().getPosition()).isEqualTo(2);
    }

    @Test
    void ownershipAndAuthenticationAreRequiredAndMissingParentIs404() throws Exception {
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(ids(first.getId(), second.getId())))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON).content(ids(first.getId(), second.getId())))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/experiences/" + UUID.randomUUID() + "/chapters/reorder")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"chapterIds\":[]}"))
                .andExpect(status().isNotFound());
        assertOriginalOrder();
    }

    @Test
    void emptyExperienceAcceptsEmptyPermutation() throws Exception {
        chapters.deleteAll();
        reorder("{\"chapterIds\":[]}").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void swaggerDescribesReorderAndItsFailureResponses() throws Exception {
        mvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/experiences/{experienceId}/chapters/reorder'].put.summary")
                        .value("Atomically reorder all chapters"))
                .andExpect(jsonPath("$.paths['/api/experiences/{experienceId}/chapters/reorder'].put.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/experiences/{experienceId}/chapters/reorder'].put.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/experiences/{experienceId}/chapters/reorder'].put.security[0].bearerAuth").exists());
    }

    private ResultActions reorder(String body) throws Exception {
        return mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String ids(UUID... ids) {
        return "{\"chapterIds\":[" + java.util.Arrays.stream(ids).map(id -> "\"" + id + "\"")
                .collect(java.util.stream.Collectors.joining(",")) + "]}";
    }

    private void assertOriginalOrder() {
        assertThat(chapters.findAllByExperience_IdOrderByPositionAsc(experience.getId()))
                .extracting(Chapter::getId).containsExactly(first.getId(), second.getId());
        assertThat(chapters.findById(first.getId()).orElseThrow().getPosition()).isEqualTo(1);
        assertThat(chapters.findById(second.getId()).orElseThrow().getPosition()).isEqualTo(2);
    }
}
