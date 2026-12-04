package com.morality.backend.character;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceRepository;
import com.morality.backend.security.JwtService;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:character-roles;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "JWT_SECRET=${random.value}${random.value}"
})
@AutoConfigureMockMvc
class CharacterRoleIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CharacterRepository characters;
    @Autowired ExperienceRepository experiences;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;

    private String root;
    private String authorization;

    @BeforeEach
    void setUp() {
        characters.deleteAll();
        experiences.deleteAll();
        users.deleteAll();
        User owner = users.saveAndFlush(new User("roles@example.com", "Writer", "unused-test-hash"));
        Experience experience = experiences.saveAndFlush(new Experience("Roles", null, owner));
        root = "/api/experiences/" + experience.getId() + "/characters";
        authorization = "Bearer " + jwt.issue(owner);
    }

    @ParameterizedTest
    @EnumSource(CharacterRole.class)
    void eachStudioRolePersistsAndIsReturnedOnAllReadRoutes(CharacterRole role) throws Exception {
        String response = mvc.perform(post(root).header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mira\",\"description\":\"A narrative character\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value(role.name()))
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(json.readTree(response).get("id").asString());
        assertThat(characters.findById(id).orElseThrow().getRole()).isEqualTo(role);
        mvc.perform(get(root + "/" + id).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value(role.name()));
        mvc.perform(get(root).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].role").value(role.name()));
    }

    @Test
    void legacyRequestsDefaultOnCreateAndPreserveRoleOnUpdate() throws Exception {
        String response = mvc.perform(post(root).header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mira\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("SUPPORTING"))
                .andReturn().getResponse().getContentAsString();
        String path = root + "/" + json.readTree(response).get("id").asString();
        mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, authorization).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mira\",\"role\":\"PROTAGONIST\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("PROTAGONIST"));
        mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, authorization).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("PROTAGONIST"));
        mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, authorization).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed again\",\"role\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("PROTAGONIST"));
    }

    @Test
    void anotherWriterCannotChangeNarrativeRole() throws Exception {
        String response = mvc.perform(post(root).header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mira\",\"role\":\"PROTAGONIST\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(json.readTree(response).get("id").asString());
        User otherWriter = users.saveAndFlush(new User("other-roles@example.com", "Other writer", "unused-test-hash"));

        mvc.perform(put(root + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.issue(otherWriter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mira\",\"role\":\"ANTAGONIST\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertThat(characters.findById(id).orElseThrow().getRole()).isEqualTo(CharacterRole.PROTAGONIST);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"ADMIN\"", "\"protagonist\"", "\"\"", "0", "true", "{}"})
    void invalidRolesAreRejectedWithoutWritingCharacters(String roleJson) throws Exception {
        mvc.perform(post(root).header(HttpHeaders.AUTHORIZATION, authorization).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mira\",\"role\":" + roleJson + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        assertThat(characters.count()).isZero();
    }
}
