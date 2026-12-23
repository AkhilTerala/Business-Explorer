package in.eb.discovery;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.test.annotation.DirtiesContext
@ActiveProfiles("local")
class DiscoveryTest {
    static final TestDatabase database = new TestDatabase();
    static final String FEED = "/opportunities";
    static final String CAFE = "20000000-0000-4000-8000-000000000001";
    static final String JOB = "30000000-0000-4000-8000-000000000001";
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

    private JsonNode get(String path, int status) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path)).build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), response.body());
        var data = json.readTree(response.body());
        if (status >= 400) {
            assertTrue(response.headers().firstValue("content-type").orElse("").startsWith("application/problem+json"));
            assertTrue(data.has("traceId") && data.has("code"));
        }
        return data;
    }

    @Test
    void healthIsPublicMinimalAndRespectsApplicationReadiness(
            @Autowired org.springframework.context.ApplicationContext context) throws Exception {
        for (String path : new String[]{"live", "ready"}) {
            var response = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/health/" + path))
                    .header("Cookie", "EB_LOCAL=" + "a".repeat(43)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertEquals("{\"status\":\"UP\"}", response.body());
            assertEquals("no-store", response.headers().firstValue("Cache-Control").orElseThrow());
            assertTrue(response.headers().allValues("Set-Cookie").isEmpty());
        }
        try {
            org.springframework.boot.availability.AvailabilityChangeEvent.publish(context,
                    org.springframework.boot.availability.ReadinessState.REFUSING_TRAFFIC);
            var response = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/health/ready"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(503, response.statusCode());
            assertEquals("{\"status\":\"DOWN\"}", response.body());
        } finally {
            org.springframework.boot.availability.AvailabilityChangeEvent.publish(context,
                    org.springframework.boot.availability.ReadinessState.ACCEPTING_TRAFFIC);
        }
        var denied = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/health/ready"))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(403, denied.statusCode());
    }

    @Test
    void localDiscoveryAndProfiles() throws Exception {
        var area = get("/localities", 200).get("items").get(0);
        assertTrue(area.has("nameTe"));
        var rows = get(FEED + "?q=SHIFT&type=JOB&localityId=" + area.get("id").asString(), 200).get("items");
        assertEquals(1, rows.size());
        assertEquals(get(FEED + "/" + JOB, 200), rows.get(0));
        assertEquals(1800000, rows.get(0).at("/details/pay/minPaise").asInt());
        assertEquals(rows, get(FEED + "?q=cafe%20shift", 200).get("items"));
        assertEquals(rows, get(FEED + "?q=caf%C3%A9%20shift", 200).get("items"));
        var profile = get("/businesses/" + CAFE, 200);
        assertEquals(2, get(profile.get("opportunitiesUrl").asString().substring("/api/v1".length()), 200).get("items").size());
        assertEquals(1, get(FEED + "?contentLanguage=te&q=సహాయకుడు", 200).get("items").size());
    }

    @Test
    void prefixesMatchAcrossPublicFieldsAndPreserveTelugu() throws Exception {
        for (String query : List.of("copp%20train", "Caf%C3%A9%20plan%20KPH", "baris%20super")) {
            assertEquals(JOB, get(FEED + "?q=" + query, 200).at("/items/0/id").asString());
        }
        assertEquals("Bakery Assistant", get(FEED + "?q=food%20hyg", 200).at("/items/0/title").asString());
        assertEquals(3, get(FEED + "?q=కూకట్‌పల్లి", 200).get("items").size());
        assertEquals(1, get(FEED + "?q=సహాయ", 200).get("items").size());
        assertEquals(1, get(FEED + "?q=weekday%20work", 200).get("items").size());
        assertEquals(0, get(FEED + "?q=%21%26%7C%2A", 200).get("items").size());
        assertEquals(0, get(FEED + "?q=barista%7Cmechanic", 200).get("items").size());
        assertEquals(0, get(FEED + "?q=copp%20Miyapur", 200).get("items").size());
    }

    @Test
    void rankedSearchPagesAcrossTiersAndBindsCursorToQueryAndOrder() throws Exception {
        String path = FEED + "?q=barista&limit=1";
        var newest = get(path, 200);
        assertEquals(JOB, newest.at("/items/0/id").asString());
        var best = get(path + "&sort=RELEVANCE", 200);
        assertEquals("Part-time Barista", best.at("/items/0/title").asString());
        String token = best.get("nextCursor").asString();
        var rest = get(path + "&sort=RELEVANCE&cursor=" + token, 200);
        assertEquals(JOB, rest.at("/items/0/id").asString());
        assertTrue(rest.get("nextCursor").isNull());
        get(path + "&cursor=" + token, 400);
        get(path + "&sort=RELEVANCE&cursor=1" + token.substring(1), 400);
        get(FEED + "?q=bar&sort=RELEVANCE&cursor=" + token, 400);
        get(path + "&sort=RELEVANCE&cursor=" + newest.get("nextCursor").asString(), 400);
    }

    @Test
    void validatesAndFiltersTypedTerms() throws Exception {
        for (String query : List.of("sort=RELEVANCE", "sort=OTHER", "type=JOB&minPayPaise=1", "type=JOB&minInvestmentPaise=0",
                "employmentType=FULL_TIME", "limit=51", "limit=0", "type=OTHER", "localityId=bad",
                "type=FRANCHISE&maxInvestmentPaise=0&minInvestmentPaise=1", "q=" + "a".repeat(101))) {
            assertTrue(get(FEED + "?" + query, 422).has("fieldErrors"));
        }
        assertEquals(1, get(FEED + "?type=JOB&payPeriod=MONTH&minPayPaise=2200000", 200).get("items").size());
        assertEquals(1, get(FEED + "?type=PARTNERSHIP&maxInvestmentPaise=0", 200).get("items").size());
        var franchises = get(FEED + "?type=FRANCHISE&minInvestmentPaise=80000000", 200).get("items");
        assertEquals(1, franchises.size());
        assertTrue(franchises.get(0).get("details").has("authorizationSummary"));
        assertFalse(franchises.toString().matches(".*(FileId|EvidenceId|phone|email|objectKey).*"));
        get("/admin/metrics", 401);
        get("/admin/unmapped", 403);
    }

    @Test
    void keysetPagingUsesUuidForTiesAndRejectsChangedFilters() throws Exception {
        jdbc.update("UPDATE opportunity SET published_at=now()-interval '2 days' WHERE type='PARTNERSHIP'");
        var first = get(FEED + "?limit=1&type=PARTNERSHIP", 200);
        String token = first.get("nextCursor").asString();
        var rest = get(FEED + "?type=PARTNERSHIP&cursor=" + token, 200);
        assertEquals(2, rest.get("items").size());
        assertTrue(rest.get("nextCursor").isNull());
        assertNotEquals(first.at("/items/0/id"), rest.at("/items/0/id"));
        get(FEED + "?type=JOB&cursor=" + token, 400);
        get(FEED + "?cursor=invalid", 400);
    }

    @Test
    void hidesInactiveRowsEverywhere() throws Exception {
        try {
            for (String status : List.of("PENDING", "SUSPENDED")) {
                jdbc.update("UPDATE business SET status=? WHERE id=?::uuid", status, CAFE);
                get("/businesses/" + CAFE, 404);
                get(FEED + "/" + JOB, 404);
                assertEquals(0, get(FEED + "?businessId=" + CAFE, 200).get("items").size());
                assertEquals(0, get(FEED + "?q=copp&sort=RELEVANCE", 200).get("items").size());
            }
            jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid", CAFE);
            for (String status : List.of("DRAFT", "PENDING", "CLOSED", "EXPIRED", "PUBLISHED")) {
                jdbc.update("UPDATE opportunity SET status=? WHERE id=?::uuid", status, JOB);
                if (status.equals("PUBLISHED")) {
                    jdbc.update("UPDATE opportunity SET expires_at=now() WHERE id=?::uuid", JOB);
                }
                get(FEED + "/" + JOB, 404);
                assertEquals(0, get(FEED + "?q=supervisor", 200).get("items").size());
            }
        } finally {
            jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid", CAFE);
            jdbc.update("UPDATE opportunity SET status='PUBLISHED', expires_at=now()+interval '1 day' WHERE id=?::uuid", JOB);
        }
    }

    @Test
    void countsIgnoreAreaAndPageButRespectOtherFiltersAndVisibility() throws Exception {
        var places = get("/localities", 200).get("items");
        String kphb = places.get(0).get("id").asString();
        String miyapur = places.get(2).get("id").asString();
        var feed = get(FEED + "?limit=1", 200);
        assertEquals(12, feed.get("total").asInt());
        assertEquals(4, feed.at("/localityCounts/0/count").asInt());
        assertEquals(3, feed.at("/localityCounts/1/count").asInt());
        assertEquals(5, feed.at("/localityCounts/2/count").asInt());
        var empty = get(FEED + "?q=baris&type=JOB&localityId=" + miyapur, 200);
        assertEquals(0, empty.get("total").asInt());
        assertEquals(2, empty.at("/localityCounts/0/count").asInt());
        assertEquals(0, empty.at("/localityCounts/2/count").asInt());
        var range = get(FEED + "?type=JOB&payPeriod=MONTH&minPayPaise=2200000", 200);
        assertEquals(1, range.get("total").asInt());
        assertEquals(1, range.at("/localityCounts/0/count").asInt());
        assertEquals(kphb, range.at("/localityCounts/0/localityId").asString());
        try {
            jdbc.update("UPDATE business SET status='SUSPENDED' WHERE id=?::uuid", CAFE);
            var hidden = get(FEED + "?q=baris", 200);
            assertEquals(0, hidden.get("total").asInt());
            assertEquals(0, hidden.at("/localityCounts/0/count").asInt());
        } finally {
            jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid", CAFE);
        }
    }

    @Test
    void disabledAreasCannotContributeHitsOrCounts() throws Exception {
        String area = get("/localities", 200).at("/items/0/id").asString();
        try {
            jdbc.update("UPDATE locality SET enabled=false WHERE id=?::uuid", area);
            var remaining = get(FEED + "?q=baris&sort=RELEVANCE", 200);
            assertEquals(0, remaining.get("items").size());
            assertEquals(0, remaining.get("total").asInt());
            assertEquals(2, remaining.get("localityCounts").size());
            get(FEED + "?localityId=" + area, 422);
            jdbc.update("UPDATE locality SET enabled=false");
            var empty = get(FEED, 200);
            assertEquals(0, empty.get("items").size());
            assertEquals(0, empty.get("localityCounts").size());
            assertTrue(empty.get("nextCursor").isNull());
        } finally {
            jdbc.update("UPDATE locality SET enabled=true");
        }
    }

    @Test
    void multipleAreasAreAnOrderIndependentSetForPaging() throws Exception {
        var places = get("/localities", 200).get("items");
        String a = "?localityId=" + places.get(0).get("id").asString();
        String b = "?localityId=" + places.get(1).get("id").asString();
        var first = get(FEED + a + "&" + b.substring(1) + "&limit=2", 200);
        assertEquals(7, first.get("total").asInt());
        var cursor = "&cursor=" + first.get("nextCursor").asString();
        var rest = get(FEED + b + "&" + a.substring(1) + cursor, 200);
        assertEquals(5, rest.get("items").size());
        assertEquals(first.get("localityCounts"), rest.get("localityCounts"));
        assertEquals(7, rest.get("total").asInt());
        get(FEED + b + cursor, 400);
        get(FEED + a + "&" + a.substring(1), 422);
        get(FEED + a + "&localityId=invalid", 422);
        get(FEED + a + "&localityId=" + UUID.randomUUID(), 422);
    }

    @Test
    void databaseGuardsTypePresenceAndRange() {
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("INSERT INTO partnership_detail(opportunity_id) VALUES (?::uuid)", JOB));
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("DELETE FROM job_detail WHERE opportunity_id=?::uuid", JOB));
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("UPDATE job_detail SET pay_max_paise=1 WHERE opportunity_id=?::uuid", JOB));
    }
}
