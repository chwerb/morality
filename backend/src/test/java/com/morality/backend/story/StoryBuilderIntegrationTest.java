package com.morality.backend.story;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.character.Character;
import com.morality.backend.character.CharacterRepository;
import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceRepository;
import com.morality.backend.media.MediaAsset;
import com.morality.backend.media.MediaAssetRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Exercises HTTP validation, JWT ownership, service rules and real JPA relationships together. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:story-builder-crud;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "JWT_SECRET=${random.value}${random.value}"
})
@AutoConfigureMockMvc
class StoryBuilderIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ExperienceRepository experiences;
    @Autowired ChapterRepository chapters;
    @Autowired CharacterRepository characters;
    @Autowired MediaAssetRepository media;
    @Autowired SceneRepository scenes;
    @Autowired JwtService jwt;

    private User owner;
    private Experience experience;
    private Chapter chapter;
    private String token;
    private String otherToken;
    private String root;

    @BeforeEach
    void fixture() {
        // Unique fixtures avoid deleting any persistent data or depending on test execution order.
        owner = users.saveAndFlush(new User(UUID.randomUUID() + "@example.com", "Writer", "test-only-hash"));
        User other = users.saveAndFlush(new User(UUID.randomUUID() + "@example.com", "Other", "test-only-hash"));
        token = jwt.issue(owner);
        otherToken = jwt.issue(other);
        experience = experiences.saveAndFlush(new Experience("A branching story", null, owner));
        chapter = chapters.saveAndFlush(new Chapter(experience, "Arrival", null, 1));
        root = "/api/experiences/" + experience.getId() + "/scenes";
    }

    @Test
    void managementResponsesCountActualScenesAcrossCreationMovesReorderAndDeletion() throws Exception {
        String experiencePath = "/api/experiences/" + experience.getId();
        String chapterPath = experiencePath + "/chapters";
        assertThat(scenes.countByChapter_Id(chapter.getId())).isZero();
        assertThat(scenes.countByChapter_Experience_Id(experience.getId())).isZero();
        assertSceneCounts(0, chapter.getId(), 0);
        String emptyExperienceId = body(asOwner(post("/api/experiences").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Empty experience\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sceneCount").value(0)))
                .get("id").asString();
        UUID secondId = UUID.fromString(body(asOwner(post(chapterPath).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Second\",\"position\":2}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sceneCount").value(0)))
                .get("id").asString());
        String id = scene("ENDING", "Counted scene");
        assertThat(scenes.countByChapter_Id(chapter.getId())).isEqualTo(1);
        assertSceneCounts(1, chapter.getId(), 1);
        assertSceneCounts(1, secondId, 0);
        asOwner(get("/api/experiences/" + emptyExperienceId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sceneCount").value(0));
        asOwner(put(experiencePath).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Revised story\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sceneCount").value(1));
        asOwner(put(chapterPath + "/" + chapter.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Revised arrival\",\"position\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sceneCount").value(1));
        asOwner(put(chapterPath + "/reorder").contentType(MediaType.APPLICATION_JSON)
                .content("{\"chapterIds\":[\"" + secondId + "\",\"" + chapter.getId() + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(secondId.toString()))
                .andExpect(jsonPath("$[0].sceneCount").value(0))
                .andExpect(jsonPath("$[1].id").value(chapter.getId().toString()))
                .andExpect(jsonPath("$[1].sceneCount").value(1));
        asOwner(put(root + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(secondId, "ENDING", "Moved", null, "")))
                .andExpect(status().isOk());
        assertThat(scenes.countByChapter_Id(chapter.getId())).isZero();
        assertThat(scenes.countByChapter_Id(secondId)).isEqualTo(1);
        assertThat(scenes.countByChapter_Experience_Id(experience.getId())).isEqualTo(1);
        assertSceneCounts(1, chapter.getId(), 0);
        assertSceneCounts(1, secondId, 1);
        asOwner(get("/api/experiences/" + emptyExperienceId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sceneCount").value(0));
        asOwner(delete(root + "/" + id)).andExpect(status().isNoContent());
        assertThat(scenes.countByChapter_Experience_Id(experience.getId())).isZero();
        assertSceneCounts(0, chapter.getId(), 0);
        assertSceneCounts(0, secondId, 0);
    }

    @Test
    void managementSceneCountsStayWithinOwnedExperienceAndChapterBoundaries() throws Exception {
        scene("ENDING", "Owned scene");
        String otherExperience = body(mvc.perform(post("/api/experiences")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Private story\"}")).andExpect(status().isCreated()))
                .get("id").asString();
        String otherPath = "/api/experiences/" + otherExperience;
        UUID otherChapter = UUID.fromString(body(mvc.perform(post(otherPath + "/chapters")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Private chapter\",\"position\":1}")).andExpect(status().isCreated()))
                .get("id").asString());
        mvc.perform(post(otherPath + "/scenes").header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                .contentType(MediaType.APPLICATION_JSON).content(sceneRequest(otherChapter, "ENDING", "Private scene", null, "")))
                .andExpect(status().isCreated());

        assertSceneCounts(1, chapter.getId(), 1);
        asOwner(get("/api/experiences")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        asOwner(get(otherPath)).andExpect(status().isForbidden());
        asOwner(get(otherPath + "/chapters")).andExpect(status().isForbidden());
        asOwner(get(otherPath + "/chapters/" + otherChapter)).andExpect(status().isForbidden());
        asOwner(get("/api/experiences/" + experience.getId() + "/chapters/" + otherChapter))
                .andExpect(status().isNotFound());
        mvc.perform(get(otherPath).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sceneCount").value(1));
        mvc.perform(get("/api/experiences/" + experience.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sceneCrudPersistsChapterCoordinatesConnectionsAndAppearance() throws Exception {
        String ending = scene("ENDING", "Return home");
        JsonNode created = body(asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "NARRATIVE", " Arrival ", ending,
                        ",\"appearance\":{\"backgroundColor\":\"#102030\",\"textColor\":\"#FFFFFF\",\"alignment\":\"CENTER\",\"fontSize\":24,\"spacing\":16}")))
                .andExpect(status().isCreated()));
        String id = created.get("id").asString();
        assertThat(created.get("title").asString()).isEqualTo("Arrival");
        assertThat(created.get("chapterId").asString()).isEqualTo(chapter.getId().toString());
        asOwner(get(root + "/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.positionX").value(100.5))
                .andExpect(jsonPath("$.positionY").value(-20.25))
                .andExpect(jsonPath("$.nextSceneId").value(ending))
                .andExpect(jsonPath("$.appearance.backgroundColor").value("#102030"));
        asOwner(get(root)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        Chapter second = chapters.saveAndFlush(new Chapter(experience, "Departure", null, 2));
        asOwner(put(root + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(second.getId(), "REFLECTION", "Consider your decision", null, "")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.chapterId").value(second.getId().toString()))
                .andExpect(jsonPath("$.type").value("REFLECTION"));
        asOwner(get(root + "/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Consider your decision"));
        asOwner(delete(root + "/" + id)).andExpect(status().isNoContent());
        asOwner(get(root + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void blockCrudSupportsCharacterReferencesOrderedContentAndAtomicReordering() throws Exception {
        String scene = scene("NARRATIVE", "Conversation");
        String blocks = root + "/" + scene + "/blocks";
        Character speaker = characters.saveAndFlush(new Character(experience, "Mira", null));
        String first = block(blocks, "TITLE", 10, "A difficult choice", "");
        String second = block(blocks, "DIALOGUE", 20, "What do we owe each other?",
                ",\"characterId\":\"" + speaker.getId() + "\"");
        asOwner(get(blocks)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(first)).andExpect(jsonPath("$[1].id").value(second));
        asOwner(get(blocks + "/" + second)).andExpect(status().isOk())
                .andExpect(jsonPath("$.characterId").value(speaker.getId().toString()));
        asOwner(put(blocks + "/" + first).contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"QUOTE\",\"position\":10,\"content\":\"A revised quotation\",\"appearance\":{\"fontSize\":32}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").value("A revised quotation"));
        asOwner(put(blocks + "/order").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[\"" + second + "\",\"" + first + "\"]}"))
                .andExpect(status().isOk());
        asOwner(get(blocks)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(second)).andExpect(jsonPath("$[0].position").value(1))
                .andExpect(jsonPath("$[1].id").value(first)).andExpect(jsonPath("$[1].position").value(2));
        asOwner(delete(blocks + "/" + first)).andExpect(status().isNoContent());
        asOwner(get(blocks + "/" + first)).andExpect(status().isNotFound());
        asOwner(delete(root + "/" + scene)).andExpect(status().isNoContent());
    }

    @Test
    void choicesAllowIncompleteDraftsAndSupportCrudAndOrdering() throws Exception {
        String decision = scene("DECISION", "Which way?");
        String ending = scene("ENDING", "Home");
        String choices = root + "/" + decision + "/choices";
        String unfinished = choice(choices, " Decide later ", 3, null);
        String connected = choice(choices, "Return", 1, ending);
        asOwner(get(choices + "/" + unfinished)).andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("Decide later"));
        asOwner(get(choices)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(connected));
        asOwner(put(choices + "/" + unfinished).contentType(MediaType.APPLICATION_JSON)
                .content(choiceRequest("Continue home", 3, ending)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.destinationSceneId").value(ending));
        asOwner(put(choices + "/order").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[\"" + unfinished + "\",\"" + connected + "\"]}"))
                .andExpect(status().isOk());
        asOwner(get(choices)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(unfinished)).andExpect(jsonPath("$[0].position").value(1));
        asOwner(delete(choices + "/" + connected)).andExpect(status().isNoContent());
        asOwner(get(choices + "/" + connected)).andExpect(status().isNotFound());
        // Deleting a decision removes its own outgoing choices, not the destination scene.
        asOwner(delete(root + "/" + decision)).andExpect(status().isNoContent());
        asOwner(get(root + "/" + ending)).andExpect(status().isOk());
    }

    @Test
    void duplicatePositionsAndInvalidOrderListsDoNotCorruptOrdering() throws Exception {
        String scene = scene("DECISION", "Choose");
        String blocks = root + "/" + scene + "/blocks";
        String first = block(blocks, "TEXT", 1, "First", "");
        String second = block(blocks, "TEXT", 2, "Second", "");
        asOwner(post(blocks).contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TEXT\",\"position\":1}"))
                .andExpect(status().isConflict());
        asOwner(put(blocks + "/" + second).contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TEXT\",\"position\":1}"))
                .andExpect(status().isConflict());
        for (String ids : List.of("[]", "[\"" + first + "\"]", "[\"" + first + "\",\"" + first + "\"]",
                "[\"" + first + "\",\"" + UUID.randomUUID() + "\"]")) {
            asOwner(put(blocks + "/order").contentType(MediaType.APPLICATION_JSON).content("{\"ids\":" + ids + "}"))
                    .andExpect(status().isBadRequest());
        }
        asOwner(get(blocks)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[1].id").value(second));
        String choices = root + "/" + scene + "/choices";
        String a = choice(choices, "A", 1, null);
        String b = choice(choices, "B", 2, null);
        asOwner(post(choices).contentType(MediaType.APPLICATION_JSON).content(choiceRequest("Duplicate", 1, null)))
                .andExpect(status().isConflict());
        asOwner(put(choices + "/" + b).contentType(MediaType.APPLICATION_JSON).content(choiceRequest("Duplicate", 1, null)))
                .andExpect(status().isConflict());
        asOwner(put(choices + "/order").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[\"" + a + "\",\"" + a + "\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void allSceneBlockAndChoiceOperationsRejectAnotherWriter() throws Exception {
        String scene = scene("DECISION", "Private");
        String path = root + "/" + scene;
        String block = block(path + "/blocks", "TEXT", 1, "Private", "");
        String choice = choice(path + "/choices", "Private", 1, null);
        List<MockHttpServletRequestBuilder> requests = List.of(
                get(root), get(path), post(root).contentType(MediaType.APPLICATION_JSON).content(sceneRequest(chapter.getId(), "NARRATIVE", "Private", null, "")),
                put(path).contentType(MediaType.APPLICATION_JSON).content(sceneRequest(chapter.getId(), "NARRATIVE", "Private", null, "")), delete(path),
                get(path + "/blocks"), get(path + "/blocks/" + block),
                post(path + "/blocks").contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TEXT\",\"position\":2}"),
                put(path + "/blocks/" + block).contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TEXT\",\"position\":2}"),
                delete(path + "/blocks/" + block),
                put(path + "/blocks/order").contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[\"" + block + "\"]}"),
                get(path + "/choices"), get(path + "/choices/" + choice),
                post(path + "/choices").contentType(MediaType.APPLICATION_JSON).content(choiceRequest("Private", 2, null)),
                put(path + "/choices/" + choice).contentType(MediaType.APPLICATION_JSON).content(choiceRequest("Private", 2, null)),
                delete(path + "/choices/" + choice),
                put(path + "/choices/order").contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[\"" + choice + "\"]}"));
        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                    .andExpect(status().isForbidden());
        }
        asOwner(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Private"));
    }

    @Test
    void storyManagementRequiresAuthentication() throws Exception {
        String scene = UUID.randomUUID().toString();
        for (MockHttpServletRequestBuilder request : List.of(get(root), post(root), get(root + "/" + scene),
                put(root + "/" + scene), delete(root + "/" + scene), get(root + "/" + scene + "/blocks"),
                post(root + "/" + scene + "/blocks"), get(root + "/" + scene + "/choices"),
                post(root + "/" + scene + "/choices"))) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        mvc.perform(get(root).header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void foreignExperienceConnectionsChaptersAndCharactersAreRejected() throws Exception {
        Experience foreign = experiences.saveAndFlush(new Experience("Other story", null, owner));
        Chapter foreignChapter = chapters.saveAndFlush(new Chapter(foreign, "Other chapter", null, 1));
        Character foreignCharacter = characters.saveAndFlush(new Character(foreign, "Other character", null));
        MediaAsset foreignMedia = media.saveAndFlush(new MediaAsset(foreign, "image.png",
                UUID.randomUUID() + ".png", "image/png", 123));
        String foreignRoot = "/api/experiences/" + foreign.getId() + "/scenes";
        String foreignScene = body(asOwner(post(foreignRoot).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(foreignChapter.getId(), "ENDING", "Other ending", null, "")))
                .andExpect(status().isCreated())).get("id").asString();
        asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(foreignChapter.getId(), "NARRATIVE", "Wrong chapter", null, "")))
                .andExpect(status().isNotFound());
        asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "NARRATIVE", "Wrong connection", foreignScene, "")))
                .andExpect(status().isNotFound());
        String decision = scene("DECISION", "A decision");
        asOwner(post(root + "/" + decision + "/choices").contentType(MediaType.APPLICATION_JSON)
                .content(choiceRequest("Wrong destination", 1, foreignScene))).andExpect(status().isNotFound());
        asOwner(post(root + "/" + decision + "/blocks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"DIALOGUE\",\"position\":1,\"characterId\":\"" + foreignCharacter.getId() + "\"}"))
                .andExpect(status().isNotFound());
        asOwner(post(root + "/" + decision + "/blocks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"IMAGE\",\"position\":1,\"mediaAssetId\":\"" + foreignMedia.getId() + "\"}"))
                .andExpect(status().isNotFound());
        asOwner(get(root + "/" + foreignScene)).andExpect(status().isNotFound());
    }

    @Test
    void nestedBlockAndChoiceIdsCannotBeAddressedThroughAnotherScene() throws Exception {
        String first = scene("DECISION", "First");
        String second = scene("DECISION", "Second");
        String block = block(root + "/" + first + "/blocks", "TEXT", 1, "First", "");
        String choice = choice(root + "/" + first + "/choices", "First", 1, null);
        String wrongBlock = root + "/" + second + "/blocks/" + block;
        String wrongChoice = root + "/" + second + "/choices/" + choice;
        asOwner(get(wrongBlock)).andExpect(status().isNotFound());
        asOwner(delete(wrongBlock)).andExpect(status().isNotFound());
        asOwner(put(wrongBlock).contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TEXT\",\"position\":1}"))
                .andExpect(status().isNotFound());
        asOwner(get(wrongChoice)).andExpect(status().isNotFound());
        asOwner(delete(wrongChoice)).andExpect(status().isNotFound());
        asOwner(put(wrongChoice).contentType(MediaType.APPLICATION_JSON).content(choiceRequest("Wrong", 1, null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void endingAndDecisionRulesRejectInvalidOutgoingConnectionsAndUnsafeTypeChanges() throws Exception {
        String end = scene("ENDING", "The end");
        String narrative = scene("NARRATIVE", "Continue");
        String decision = scene("DECISION", "Choose");
        asOwner(put(root + "/" + end).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "ENDING", "The end", narrative, "")))
                .andExpect(status().isBadRequest());
        asOwner(post(root + "/" + end + "/choices").contentType(MediaType.APPLICATION_JSON)
                .content(choiceRequest("Forbidden", 1, narrative))).andExpect(status().isBadRequest());
        asOwner(post(root + "/" + narrative + "/choices").contentType(MediaType.APPLICATION_JSON)
                .content(choiceRequest("Forbidden", 1, end))).andExpect(status().isBadRequest());
        asOwner(put(root + "/" + decision).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "DECISION", "Choose", end, "")))
                .andExpect(status().isBadRequest());
        choice(root + "/" + decision + "/choices", "Go home", 1, end);
        asOwner(put(root + "/" + decision).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "ENDING", "Invalid conversion", null, "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void referencedSceneCannotBeDeletedUntilIncomingConnectionIsRemoved() throws Exception {
        String end = scene("ENDING", "Destination");
        String source = body(asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "NARRATIVE", "Source", end, "")))
                .andExpect(status().isCreated())).get("id").asString();
        asOwner(delete(root + "/" + end)).andExpect(status().isConflict());
        asOwner(put(root + "/" + source).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "NARRATIVE", "Source", null, "")))
                .andExpect(status().isOk());
        asOwner(delete(root + "/" + end)).andExpect(status().isNoContent());
        String another = scene("ENDING", "Choice destination");
        String decision = scene("DECISION", "Source decision");
        String choices = root + "/" + decision + "/choices";
        String choice = choice(choices, "Continue", 1, another);
        asOwner(delete(root + "/" + another)).andExpect(status().isConflict());
        asOwner(delete(choices + "/" + choice)).andExpect(status().isNoContent());
        asOwner(delete(root + "/" + another)).andExpect(status().isNoContent());
    }

    @Test
    void deletingConfiguredStartClearsConfigurationAndItsOwnContent() throws Exception {
        String decision = scene("DECISION", "Start");
        String path = root + "/" + decision;
        block(path + "/blocks", "TEXT", 1, "Content", "");
        choice(path + "/choices", "Loop", 1, decision);
        String graph = "/api/experiences/" + experience.getId() + "/story-graph";
        asOwner(put(graph + "/start-scene").contentType(MediaType.APPLICATION_JSON)
                .content("{\"startSceneId\":\"" + decision + "\"}"))
                .andExpect(status().isOk());
        asOwner(delete(path)).andExpect(status().isNoContent());
        asOwner(get(graph)).andExpect(status().isOk())
                .andExpect(jsonPath("$.startSceneId").isEmpty())
                .andExpect(jsonPath("$.scenes").isEmpty())
                .andExpect(jsonPath("$.blocks").isEmpty())
                .andExpect(jsonPath("$.choices").isEmpty());
        // No dangling configuration prevents removing the now-empty experience.
        asOwner(delete("/api/experiences/" + experience.getId() + "/chapters/" + chapter.getId()))
                .andExpect(status().isNoContent());
        asOwner(delete("/api/experiences/" + experience.getId())).andExpect(status().isNoContent());
    }

    @Test
    void narrativeSelfConnectionDoesNotPreventDeletingItsOwnScene() throws Exception {
        String narrative = scene("NARRATIVE", "Loop");
        asOwner(put(root + "/" + narrative).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "NARRATIVE", "Loop", narrative, "")))
                .andExpect(status().isOk());
        asOwner(delete(root + "/" + narrative)).andExpect(status().isNoContent());
    }

    @Test
    void chapterContainingSceneCannotBeDeleted() throws Exception {
        scene("NARRATIVE", "Chapter content");
        asOwner(delete("/api/experiences/" + experience.getId() + "/chapters/" + chapter.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void characterReferencedByBlockCannotBeDeleted() throws Exception {
        Character character = characters.saveAndFlush(new Character(experience, "Mira", null));
        String scene = scene("NARRATIVE", "Dialogue");
        block(root + "/" + scene + "/blocks", "DIALOGUE", 1, "Hello",
                ",\"characterId\":\"" + character.getId() + "\"");
        asOwner(delete("/api/experiences/" + experience.getId() + "/characters/" + character.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void imageBlockPersistsSameExperienceMediaReference() throws Exception {
        // Storage byte validation is covered by MediaService tests; here verify the JPA relationship.
        MediaAsset image = media.saveAndFlush(new MediaAsset(experience, "image.png",
                UUID.randomUUID() + ".png", "image/png", 123));
        String scene = scene("NARRATIVE", "Illustration");
        String blocks = root + "/" + scene + "/blocks";
        String block = block(blocks, "IMAGE", 1, "Landscape",
                ",\"mediaAssetId\":\"" + image.getId() + "\"");
        asOwner(get(blocks + "/" + block)).andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaAssetId").value(image.getId().toString()));
    }

    @Test
    void invalidAppearanceAndUnboundedCoordinatesAreRejected() throws Exception {
        for (String appearance : List.of("{\"backgroundColor\":\"url(javascript:alert(1))\"}",
                "{\"textColor\":\"red\"}", "{\"fontSize\":9999}", "{\"spacing\":-1}",
                "{\"alignment\":\"ARBITRARY\"}", "{\"css\":\"position:fixed\"}")) {
            asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                    .content(sceneRequest(chapter.getId(), "NARRATIVE", "Invalid", null, ",\"appearance\":" + appearance)))
                    .andExpect(status().isBadRequest());
        }
        String scene = scene("NARRATIVE", "Content");
        asOwner(post(root + "/" + scene + "/blocks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TEXT\",\"position\":1,\"appearance\":{\"onload\":\"alert(1)\"}}"))
                .andExpect(status().isBadRequest());
        asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), "NARRATIVE", "Invalid", null, "").replace("100.5", "1000000")))
                .andExpect(status().isBadRequest());
        asOwner(post(root).contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"NARRATIVE\",\"title\":\"Missing chapter\"}"))
                .andExpect(status().isBadRequest());
        asOwner(post(root + "/" + scene + "/blocks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TEXT\",\"position\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void swaggerDocumentsStoryCrudAndReorderOperations() throws Exception {
        JsonNode paths = body(mvc.perform(get("/api-docs")).andExpect(status().isOk())).get("paths");
        String scenes = "/api/experiences/{experienceId}/scenes";
        for (String collection : List.of(scenes, scenes + "/{sceneId}/blocks", scenes + "/{sceneId}/choices")) {
            for (String method : List.of("get", "post")) {
                JsonNode operation = paths.get(collection).get(method);
                assertThat(operation.get("security").get(0).has("bearerAuth")).isTrue();
                assertThat(operation.get("responses").has(method.equals("post") ? "201" : "200")).isTrue();
                for (String error : List.of("400", "401", "403", "404")) {
                    assertThat(operation.get("responses").has(error)).as(collection + " " + method + " " + error).isTrue();
                }
            }
        }
        for (String collection : List.of(scenes + "/{sceneId}/blocks", scenes + "/{sceneId}/choices")) {
            assertThat(paths.get(collection + "/order").get("put").get("responses").has("200")).isTrue();
        }
    }

    private void assertSceneCounts(int experienceCount, UUID chapterId, int chapterCount) throws Exception {
        String path = "/api/experiences/" + experience.getId();
        asOwner(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sceneCount").value(experienceCount));
        asOwner(get("/api/experiences")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + experience.getId() + "')].sceneCount").value(contains(experienceCount)));
        asOwner(get(path + "/chapters/" + chapterId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sceneCount").value(chapterCount));
        asOwner(get(path + "/chapters")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + chapterId + "')].sceneCount").value(contains(chapterCount)));
    }

    private String scene(String type, String title) throws Exception {
        return body(asOwner(post(root).contentType(MediaType.APPLICATION_JSON)
                .content(sceneRequest(chapter.getId(), type, title, null, ""))).andExpect(status().isCreated()))
                .get("id").asString();
    }

    private String block(String path, String type, int position, String content, String extra) throws Exception {
        return body(asOwner(post(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"" + type + "\",\"position\":" + position + ",\"content\":\"" + content + "\"" + extra + "}"))
                .andExpect(status().isCreated())).get("id").asString();
    }

    private String choice(String path, String label, int position, String destination) throws Exception {
        return body(asOwner(post(path).contentType(MediaType.APPLICATION_JSON).content(choiceRequest(label, position, destination)))
                .andExpect(status().isCreated())).get("id").asString();
    }

    private String choiceRequest(String label, int position, String destination) {
        return "{\"label\":\"" + label + "\",\"position\":" + position + ",\"destinationSceneId\":" + nullableId(destination) + "}";
    }

    private String sceneRequest(UUID chapterId, String type, String title, String next, String extra) {
        return "{\"chapterId\":\"" + chapterId + "\",\"type\":\"" + type + "\",\"title\":\"" + title
                + "\",\"positionX\":100.5,\"positionY\":-20.25,\"nextSceneId\":" + nullableId(next) + extra + "}";
    }

    private String nullableId(String value) { return value == null ? "null" : "\"" + value + "\""; }

    private ResultActions asOwner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
