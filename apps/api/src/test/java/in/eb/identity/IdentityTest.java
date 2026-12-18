package in.eb.identity;

import in.eb.TestDatabase;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.test.annotation.DirtiesContext
@ActiveProfiles("local")
class IdentityTest {
    static final TestDatabase database = new TestDatabase();
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    final HttpClient http = HttpClient.newHttpClient();
    final JsonMapper json = new JsonMapper();

    @DynamicPropertySource
    static void isolate(DynamicPropertyRegistry properties) {
        database.configure(properties);
    }

    @AfterAll
    static void cleanup(@Autowired JdbcTemplate jdbc) {
        database.cleanup(jdbc);
    }

    private record Browser(String cookie, String csrf) {}
    private record Challenge(UUID id, String code) {}

    private HttpResponse<String> call(Browser browser, String method, String path, Object body, String version)
            throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/" + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .header("Content-Type", "application/json");
        if (browser != null) request.header("Cookie", browser.cookie).header("X-CSRF-Token", browser.csrf);
        if (version != null) request.header("If-Match", version);
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        if (response.statusCode() >= 400) {
            assertTrue(json.readTree(response.body()).has("traceId"));
            assertFalse(response.body().contains("+1202"));
        }
        return response;
    }

    private Browser browser(HttpResponse<String> response) {
        assertEquals(200, response.statusCode());
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.contains("HttpOnly") && cookie.contains("SameSite=Lax"));
        return new Browser(cookie.split(";")[0], json.readTree(response.body()).get("csrfToken").asString());
    }

    private Browser start() throws Exception { return browser(call(null, "GET", "session", null, null)); }

    private HttpResponse<String> send(Browser b, String suffix) throws Exception {
        return call(b, "POST", "auth/otp/challenges", Map.of("phone", "+120255501" + suffix), null);
    }

    private Challenge challenge(Browser b, String suffix) throws Exception {
        var response = send(b, suffix);
        assertEquals(202, response.statusCode());
        var receipt = json.readTree(response.body());
        assertEquals(2, receipt.size());
        UUID id = UUID.fromString(receipt.get("challengeId").asString());
        var inbox = call(b, "POST", "local/inbox", Map.of("challengeId", id), null);
        assertEquals(200, inbox.statusCode());
        return new Challenge(id, json.readTree(inbox.body()).get("code").asString());
    }

    private HttpResponse<String> verify(Browser b, Challenge c) throws Exception {
        return call(b, "POST", "auth/otp/verify", Map.of("challengeId", c.id, "code", c.code), null);
    }

    private Browser login(String suffix) throws Exception {
        var guest = start();
        return browser(verify(guest, challenge(guest, suffix)));
    }

    @Test
    void rotatesTokensAndRevokesStaleSessions() throws Exception {
        var guest = start();
        assertEquals(401, call(guest, "GET", "me", null, null).statusCode());
        assertEquals(403, send(new Browser(guest.cookie, "wrong"), "01").statusCode());
        assertEquals(422, send(guest, "001").statusCode());
        var otp = challenge(guest, "01");
        assertEquals(422, verify(start(), otp).statusCode());
        var result = verify(guest, otp);
        var user = browser(result);
        assertNotEquals(guest.csrf, user.csrf);
        assertNotEquals(guest.cookie, user.cookie);
        assertEquals("SEEKER", json.readTree(result.body()).at("/user/roles/0").asString());
        assertEquals(403, verify(guest, otp).statusCode());
        assertEquals(403, call(new Browser(user.cookie, guest.csrf), "DELETE", "session", null, null).statusCode());
        assertEquals(204, call(user, "DELETE", "session", null, null).statusCode());
        assertEquals(401, call(user, "GET", "me", null, null).statusCode());
    }

    @Test
    void profileIsPrivateVersionedAndSurvivesSignIn() throws Exception {
        Browser user = login("02");
        var first = call(user, "GET", "me", null, null);
        String tag = first.headers().firstValue("ETag").orElseThrow();
        var values = Map.of("displayName", "Sample", "skills", List.of("Baking"),
                "interests", List.of("Retail"), "experience", "One year", "investmentBudgetPaise", 12300,
                "localityId", "10000000-0000-4000-8000-000000000001", "language", "te");
        assertEquals(428, call(user, "PATCH", "me", values, null).statusCode());
        assertEquals(400, call(user, "PATCH", "me", Map.of("roles", List.of("ADMIN")), tag).statusCode());
        assertEquals(422, call(user, "PATCH", "me", Map.of("localityId", UUID.randomUUID()), tag).statusCode());
        assertEquals(422, call(user, "PATCH", "me", Map.of("skills", List.of(" ")), tag).statusCode());
        assertEquals(422, call(user, "PATCH", "me", Map.of("investmentBudgetPaise", -1), tag).statusCode());
        var updated = call(user, "PATCH", "me", values, tag);
        assertEquals(200, updated.statusCode(), updated.body());
        assertEquals(412, call(user, "PATCH", "me", values, tag).statusCode());
        var again = login("02");
        var profile = call(again, "GET", "me", null, null);
        var data = json.readTree(profile.body());
        assertEquals(12300, data.get("investmentBudgetPaise").asInt());
        assertEquals("te", data.get("language").asString());
        assertEquals("Baking", data.at("/skills/0").asString());
        assertFalse(data.has("phone"));
        var other = call(login("03"), "GET", "me", null, null);
        assertFalse(other.body().contains("Baking"));
        var clear = call(again, "PATCH", "me", Collections.singletonMap("investmentBudgetPaise", null),
                updated.headers().firstValue("ETag").orElseThrow());
        assertTrue(json.readTree(clear.body()).get("investmentBudgetPaise").isNull());
        assertEquals("Sample", json.readTree(clear.body()).get("displayName").asString());
        jdbc.update("UPDATE account SET status='SUSPENDED' WHERE id=?::uuid", data.get("id").asString());
        assertEquals(401, call(user, "GET", "me", null, null).statusCode());
    }

    @Test
    void enforcesExpiryAndRateLimitsAndPurgesSensitiveFields() throws Exception {
        Browser guest = start();
        var expired = challenge(guest, "04");
        jdbc.update("UPDATE otp_challenge SET expires_at=now() WHERE id=?", expired.id);
        assertEquals(422, verify(guest, expired).statusCode());
        Challenge code = challenge(guest, "04");
        var wrong = new Challenge(code.id, "000000".equals(code.code) ? "111111" : "000000");
        for (int i = 0; i < 4; i++) assertEquals(422, verify(guest, wrong).statusCode());
        assertEquals(429, verify(guest, wrong).statusCode());
        assertEquals(422, verify(guest, code).statusCode());
        assertTrue(jdbc.queryForObject("SELECT encrypted_phone IS NULL AND verifier IS NULL FROM otp_challenge WHERE id=?",
                Boolean.class, code.id));
        challenge(guest, "04");
        var limited = send(start(), "04");
        assertEquals(429, limited.statusCode());
        assertTrue(limited.headers().firstValue("Retry-After").isPresent());
    }

    @Test
    void onlyOneConcurrentVerificationCanConsumeTheCode() throws Exception {
        var guest = start();
        var otp = challenge(guest, "05");
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> verify(guest, otp).statusCode());
            var b = pool.submit(() -> verify(guest, otp).statusCode());
            assertEquals(Set.of(200,403), Set.of(a.get(), b.get()));
        }
    }

    @Test
    void reloadsServerGrantedRolesAndEnforcesSessionExpiry() throws Exception {
        var user = login("06");
        var id = UUID.fromString(json.readTree(call(user, "GET", "me", null, null).body()).get("id").asString());
        jdbc.update("INSERT INTO account_role(account_id,role) VALUES (?,'OWNER'),(?,'ADMIN')", id, id);
        var roles = json.readTree(call(user, "GET", "session", null, null).body()).at("/user/roles");
        assertEquals(json.valueToTree(List.of("ADMIN","OWNER","SEEKER")), roles);
        jdbc.update("DELETE FROM account_role WHERE account_id=?", id);
        assertEquals(403, call(user, "GET", "me", null, null).statusCode());
        jdbc.update("UPDATE web_session SET expires_at=now() WHERE account_id=?", id);
        assertEquals(401, call(user, "GET", "me", null, null).statusCode());
    }
}
