package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MetricsTest extends AccountHttpTest {
    private static final String PATH = "admin/metrics?from=2026-01-01&to=2026-02-01";

    @Test
    void protectsAggregatesAndSeparatesLiveSupplyFromDatedActivity() throws Exception {
        assertEquals(401,call(null,"GET",PATH,null,null).statusCode());
        var seeker = login("27");
        assertEquals(403,call(seeker,"GET",PATH,null,null).statusCode());
        var admin = login("98");
        assertEquals(422,call(admin,"GET","admin/metrics?from=2026-02-01&to=2026-01-01",null,null).statusCode());
        assertEquals(422,call(admin,"GET",PATH+"&type=BAD",null,null).statusCode());
        var result = call(admin,"GET",PATH,null,null);
        assertEquals(200,result.statusCode(),result.body());
        var initial = json.readTree(result.body());
        assertEquals(12,initial.at("/activity/live").asInt());
        assertTrue(initial.at("/activity/medianMinutes").isNull());
        var receipt = call(seeker,"POST","opportunities/30000000-0000-4000-8000-000000000001/applications",Map.of(),null);
        assertEquals(201,receipt.statusCode());
        jdbc.update("""
            UPDATE application SET submitted_at='2025-12-31 18:30:00Z',
                first_owner_response_at='2025-12-31 19:00:00Z', status='ACCEPTED'
            """);
        jdbc.update("""
            INSERT INTO outcome_attestation
            SELECT id,'SEEKER',seeker_id,'2026-01-31 18:29:59Z' FROM application
            """);
        var cohort = json.readTree(call(admin,"GET",PATH+"&type=JOB",null,null).body()).get("activity");
        assertEquals(1,cohort.get("applications").asInt());
        assertEquals(30.0,cohort.get("medianMinutes").asDouble());
        assertEquals(0,cohort.get("jobs").asInt());
        assertEquals(0,json.readTree(call(admin,"GET",PATH+"&type=FRANCHISE",null,null).body()).at("/activity/applications").asInt());
        jdbc.update("""
            INSERT INTO outcome_attestation SELECT a.id,'OWNER',b.account_id,'2026-01-31 18:30:00Z'
            FROM application a JOIN opportunity o ON o.id=a.opportunity_id
            JOIN business_owner b ON b.business_id=o.business_id
            """);
        assertEquals(0,json.readTree(call(admin,"GET",PATH,null,null).body()).at("/activity/jobs").asInt());
        var feb = call(admin,"GET","admin/metrics?from=2026-02-01&to=2026-03-01",null,null);
        assertEquals(1,json.readTree(feb.body()).at("/activity/jobs").asInt());
        assertEquals(0,json.readTree(feb.body()).at("/activity/applications").asInt());
    }
}
