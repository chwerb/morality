package com.morality.backend.auth;

import com.morality.backend.auth.dto.LoginRequest;
import com.morality.backend.auth.dto.RegisterRequest;
import com.morality.backend.security.CurrentUserService;
import com.morality.backend.security.JwtSettings;
import com.morality.backend.user.Role;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthIntegrationTests.AuthorizationProbe.class)
class AuthIntegrationTests {
    private static final String PASSWORD = "Valid test password 123!";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtEncoder encoder;
    @Autowired JwtSettings settings;

    @BeforeEach
    void cleanDatabase() {
        users.deleteAll();
    }

    @Test
    void registerPersistsWriterHashesPasswordAndAuthenticatesMe() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", "  Writer@Example.com  ",
                                "displayName", "  Alex  ", "password", PASSWORD, "role", "ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.user.email").value("writer@example.com"))
                .andExpect(jsonPath("$.user.displayName").value("Alex"))
                .andExpect(jsonPath("$.user.role").value("WRITER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andReturn();

        User stored = users.findByEmail("writer@example.com").orElseThrow();
        assertThat(stored.getRole()).isEqualTo(Role.WRITER);
        assertThat(stored.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, stored.getPasswordHash())).isTrue();
        assertThat(json.writeValueAsString(stored)).doesNotContain("password", stored.getPasswordHash());

        String token = json.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(stored.getId().toString()))
                .andExpect(jsonPath("$.email").value("writer@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/test/security/identity").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(stored.getId().toString()));
    }

    @Test
    void duplicateNormalizedEmailReturnsConflict() throws Exception {
        register("writer@example.com", PASSWORD);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new RegisterRequest("WRITER@example.com", "Other", PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void databaseAlsoEnforcesUniqueEmail() throws Exception {
        register("writer@example.com", PASSWORD);
        assertThatThrownBy(() -> users.saveAndFlush(new User("writer@example.com", "Other", "unused")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void concurrentRegistrationsReturnOneCreatedAndOneConflict() throws Exception {
        String body = json.writeValueAsString(new RegisterRequest("writer@example.com", "Alex", PASSWORD));
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await();
                return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                        .andReturn().getResponse().getStatus();
            });
            var second = executor.submit(() -> {
                start.await();
                return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void loginNormalizesEmailAndReturnsUsableToken() throws Exception {
        JsonNode registered = register("writer@example.com", PASSWORD);
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new LoginRequest("  WRITER@Example.com ", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(registered.get("user").get("id").asString()))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();
        String token = json.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void readerRegistrationCannotSelectWriterAndSharesLoginAndJwt() throws Exception {
        String body = """
                {"email":"reader@example.com","displayName":"Reader","password":"%s","role":"WRITER"}
                """.formatted(PASSWORD);
        var registration = mvc.perform(post("/api/auth/register-reader").contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("READER"))
                .andReturn();
        var account = json.readTree(registration.getResponse().getContentAsString()).get("user");
        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new LoginRequest("reader@example.com", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(account.get("id").asString()))
                .andReturn();
        String bearer = "Bearer " + json.readTree(login.getResponse().getContentAsString()).get("accessToken").asString();
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("READER"));
        mvc.perform(get("/api/public/experiences").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());
        mvc.perform(get("/api/experiences").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/experiences/some-id/publication").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/narrative/sessions"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/narrative/security-probe").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.get("id").asString()));
    }

    @Test
    void unknownAccountAndIncorrectPasswordHaveIdenticalErrors() throws Exception {
        register("writer@example.com", PASSWORD);
        String unknown = failedLogin("unknown@example.com", "wrong-password");
        String incorrect = failedLogin("writer@example.com", "wrong-password");
        assertThat(unknown).isEqualTo(incorrect).doesNotContain("hash", "Exception");
    }

    @Test
    void unicodePasswordsAreNotTruncatedAt72Bytes() throws Exception {
        String prefix = "ü".repeat(40);
        register("writer@example.com", prefix + "A");
        failedLogin("writer@example.com", prefix + "B");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new LoginRequest("writer@example.com", prefix + "A"))))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"email\":\"invalid\",\"displayName\":\"Alex\",\"password\":\"Valid password\"}",
            "{\"email\":\"writer@example.com\",\"displayName\":\"  \",\"password\":\"Valid password\"}",
            "{\"email\":\"writer@example.com\",\"displayName\":\"Alex\",\"password\":\"short\"}",
            "{\"email\":null,\"displayName\":null,\"password\":null}"
    })
    void invalidRegistrationReturnsFieldErrorsWithoutSaving(String requestBody) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").isMap())
                .andExpect(content().string(not(containsString("short"))));
        assertThat(users.count()).isZero();
    }

    @Test
    void overlongRegistrationFieldsAreRejected() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new RegisterRequest("a".repeat(250) + "@example.com",
                                "x".repeat(81), "p".repeat(129)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.displayName").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void invalidLoginIsValidated() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"invalid\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{broken", "null", "[]"})
    void malformedOrMissingJsonReturnsSafeError(String requestBody) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void meWithoutBearerTokenReturnsJson401() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE"})
    void managementRoutesRequireAuthentication(String method) throws Exception {
        mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method), "/api/experiences"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void malformedAndTamperedTokensAreRejected() throws Exception {
        String token = register("writer@example.com", PASSWORD).get("accessToken").asString();
        int signatureStart = token.lastIndexOf('.') + 1;
        char replacement = token.charAt(signatureStart) == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, signatureStart) + replacement + token.substring(signatureStart + 1);
        for (String invalid : List.of("not-a-jwt", tampered)) {
            assertRejected(invalid);
        }
    }

    @Test
    void expiredTokenIsRejectedWithoutGracePeriod() throws Exception {
        UUID id = UUID.fromString(register("writer@example.com", PASSWORD).get("user").get("id").asString());
        assertRejected(signedToken(id.toString(), Instant.now().minusSeconds(1), settings.issuer(), "morality-api"));
    }

    @Test
    void wrongIssuerAudienceAndInvalidSubjectAreRejected() throws Exception {
        String id = register("writer@example.com", PASSWORD).get("user").get("id").asString();
        assertRejected(signedToken(id, Instant.now().plusSeconds(60), "other-issuer", "morality-api"));
        assertRejected(signedToken(id, Instant.now().plusSeconds(60), settings.issuer(), "other-api"));
        assertRejected(signedToken("not-a-uuid", Instant.now().plusSeconds(60), settings.issuer(), "morality-api"));
        assertRejected(signedToken(UUID.randomUUID().toString(), Instant.now().plusSeconds(60), settings.issuer(), "morality-api"));
    }

    @Test
    void tokenWithoutExpiryIsRejected() throws Exception {
        String id = register("writer@example.com", PASSWORD).get("user").get("id").asString();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(settings.issuer()).subject(id)
                .audience(List.of("morality-api")).issuedAt(Instant.now()).build();
        assertRejected(encode(claims));
    }

    @Test
    void deletedAccountCannotKeepUsingAnIssuedToken() throws Exception {
        JsonNode registered = register("writer@example.com", PASSWORD);
        users.deleteById(UUID.fromString(registered.get("user").get("id").asString()));
        assertRejected(registered.get("accessToken").asString());
    }

    @Test
    void authenticatedAccessDeniedExceptionReturnsJson403() throws Exception {
        String token = register("writer@example.com", PASSWORD).get("accessToken").asString();
        mvc.perform(get("/test/security/denied").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(content().string(not(containsString("internal ownership detail"))));
    }

    @Test
    void databaseRoleOverridesElevatedRoleClaimInSignedToken() throws Exception {
        String id = register("writer@example.com", PASSWORD).get("user").get("id").asString();
        String elevated = signedToken(id, Instant.now().plusSeconds(60), settings.issuer(), "morality-api");
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + elevated))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("WRITER"));
        mvc.perform(get("/test/security/admin").header(HttpHeaders.AUTHORIZATION, "Bearer " + elevated))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void healthAndSwaggerRemainPublicAndDocumentBearerAuthentication() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());
        mvc.perform(get("/swagger")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/me'].get.security[0].bearerAuth").isArray());
    }

    private JsonNode register(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new RegisterRequest(email, "Alex", password))))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private String failedLogin(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andReturn().getResponse().getContentAsString();
    }

    private String signedToken(String subject, Instant expiry, String issuer, String audience) {
        return encode(JwtClaimsSet.builder().issuer(issuer).subject(subject).audience(List.of(audience))
                .issuedAt(expiry.minusSeconds(60)).expiresAt(expiry).claim("role", "ADMIN").build());
    }

    private String encode(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private void assertRejected(String token) throws Exception {
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @RestController
    static class AuthorizationProbe {
        private final CurrentUserService currentUser;

        AuthorizationProbe(CurrentUserService currentUser) {
            this.currentUser = currentUser;
        }

        @GetMapping({"/test/security/identity", "/api/narrative/security-probe"})
        Map<String, UUID> identity() {
            return Map.of("id", currentUser.requireUserId());
        }

        @GetMapping("/test/security/denied")
        void denied() {
            throw new AccessDeniedException("internal ownership detail");
        }

        @GetMapping("/test/security/admin")
        @PreAuthorize("hasRole('ADMIN')")
        void admin() {
        }
    }
}
