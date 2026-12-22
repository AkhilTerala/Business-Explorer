package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import in.eb.DatabaseMode;
import org.flywaydb.core.Flyway;
import org.springframework.mock.env.MockEnvironment;
import in.eb.TestDatabase;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DirtiesContext
class DefaultSecurityTest {
    static final TestDatabase database = new TestDatabase();
    @DynamicPropertySource static void isolate(DynamicPropertyRegistry properties) { database.configure(properties); }
    @AfterAll static void cleanup(@Autowired JdbcTemplate jdbc) { database.cleanup(jdbc); }
    @LocalServerPort int port;

    @Test
    void rejectsLocalScriptsAndLocalStartupOnANonLocalSchema(
            @Autowired Flyway flyway, @Autowired DatabaseMode mode, @Autowired JdbcTemplate jdbc) {
        var local = Flyway.configure().configuration(flyway.getConfiguration())
                .locations("classpath:db/migration", "classpath:db/local").load();
        var locations = assertThrows(IllegalStateException.class, () -> mode.migrate(local));
        assertTrue(locations.getMessage().contains("locations"));

        var environment = new MockEnvironment();
        environment.setActiveProfiles("local");
        var demo = new DatabaseMode(environment);
        var history = assertThrows(IllegalStateException.class, () -> demo.migrate(local));
        assertTrue(history.getMessage().contains("Database history"));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM business", Integer.class));
        assertNull(jdbc.queryForObject("SELECT to_regclass(current_schema()||'.local_sample_object')", String.class));
    }

    @Test
    void nonLocalConfigurationHasNoTestInboxDeliveryOrSamples(@Autowired JdbcTemplate jdbc) throws Exception {
        String base = "http://127.0.0.1:" + port + "/api/v1/";
        var client = HttpClient.newHttpClient();
        var session = client.send(HttpRequest.newBuilder(URI.create(base + "session")).build(),
                HttpResponse.BodyHandlers.ofString());
        String cookie = session.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.startsWith("__Host-EB=") && cookie.contains("Secure") && cookie.contains("HttpOnly"));
        var data = new JsonMapper().readTree(session.body());
        assertEquals("UNAVAILABLE", data.get("deliveryMode").asString());
        for (String path : new String[]{"auth/otp/challenges", "local/inbox"}) {
            var request = HttpRequest.newBuilder(URI.create(base + path))
                    .header("Cookie", cookie.split(";")[0]).header("Content-Type", "application/json")
                    .header("X-CSRF-Token", data.get("csrfToken").asString())
                    .POST(HttpRequest.BodyPublishers.ofString("{\"phone\":\"+12025550100\"}")).build();
            assertEquals(path.equals("local/inbox") ? 403 : 503,
                    client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM account_role WHERE role='ADMIN'", Integer.class));
        assertNull(jdbc.queryForObject("SELECT to_regclass(current_schema()||'.local_sample_object')", String.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM business", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM otp_challenge", Integer.class));
    }
}
