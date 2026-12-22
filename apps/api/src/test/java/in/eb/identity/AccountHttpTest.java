package in.eb.identity;

import in.eb.TestDatabase;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.AfterAll;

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
abstract class AccountHttpTest {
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

    record Browser(String cookie, String csrf) {}
    record Challenge(UUID id, String code) {}

    HttpResponse<String> call(Browser browser, String method, String path, Object body, String version)
            throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/" + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .header("Content-Type", "application/json");
        if (browser != null) request.header("Cookie", browser.cookie).header("X-CSRF-Token", browser.csrf);
        if (version != null) request.header("If-Match", version);
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        var policy = response.headers().firstValue("Content-Security-Policy").orElseThrow();
        assertTrue(policy.contains("default-src 'none'") && policy.contains("frame-ancestors 'none'") && policy.contains("sandbox"));
        assertEquals("no-referrer", response.headers().firstValue("Referrer-Policy").orElseThrow());
        assertEquals("nosniff", response.headers().firstValue("X-Content-Type-Options").orElseThrow());
        assertEquals("DENY", response.headers().firstValue("X-Frame-Options").orElseThrow());
        if (response.statusCode() >= 400) {
            assertTrue(json.readTree(response.body()).has("traceId"));
            assertFalse(response.body().contains("+1202"));
        }
        return response;
    }

    Browser browser(HttpResponse<String> response) {
        assertEquals(200, response.statusCode());
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.contains("HttpOnly") && cookie.contains("SameSite=Lax"));
        return new Browser(cookie.split(";")[0], json.readTree(response.body()).get("csrfToken").asString());
    }

    Browser start() throws Exception { return browser(call(null, "GET", "session", null, null)); }

    HttpResponse<String> send(Browser b, String suffix) throws Exception {
        return call(b, "POST", "auth/otp/challenges", Map.of("phone", "+120255501" + suffix), null);
    }

    Challenge challenge(Browser b, String suffix) throws Exception {
        var response = send(b, suffix);
        assertEquals(202, response.statusCode());
        var receipt = json.readTree(response.body());
        assertEquals(2, receipt.size());
        UUID id = UUID.fromString(receipt.get("challengeId").asString());
        var inbox = call(b, "POST", "local/inbox", Map.of("challengeId", id), null);
        assertEquals(200, inbox.statusCode());
        return new Challenge(id, json.readTree(inbox.body()).get("code").asString());
    }

    HttpResponse<String> verify(Browser b, Challenge c) throws Exception {
        return call(b, "POST", "auth/otp/verify", Map.of("challengeId", c.id, "code", c.code), null);
    }

    Browser login(String suffix) throws Exception {
        var guest = start();
        return browser(verify(guest, challenge(guest, suffix)));
    }

    HttpResponse<String> attach(Browser user, String id, String kind, String content) throws Exception {
        String body = "--eb\r\nContent-Disposition: form-data; name=\"kind\"\r\n\r\n" + kind + "\r\n"
                + "--eb\r\nContent-Disposition: form-data; name=\"file\"; filename=\"sample.txt\"\r\nContent-Type: text/plain"
                + "\r\n\r\n" + content + "\r\n--eb--\r\n";
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/businesses/" + id + "/evidence"))
                .header("Cookie",user.cookie()).header("X-CSRF-Token",user.csrf())
                .header("Content-Type","multipart/form-data; boundary=eb")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return http.send(request,HttpResponse.BodyHandlers.ofString());
    }

}
