package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class OutcomeTest extends AccountHttpTest {
    private static final Map<String,Boolean> YES = Map.of("confirmed",true);
    String tag(HttpResponse<String> r) { return r.headers().firstValue("ETag").orElseThrow(); }

    String id(HttpResponse<String> r) { return json.readTree(r.body()).get("id").asString(); }

    // Exercise the full publication flow so the pilot journey also works without a seeded review.
    private String publish(Browser owner, Browser reviewer) throws Exception {
        var business = call(owner,"POST","businesses",BusinessTest.PROFILE,null);
        assertEquals(201,business.statusCode());
        String base = "businesses/"+id(business);
        var evidence = attach(owner,id(business),"SAMPLE_REGISTRATION",
                "EB SAMPLE REGISTRATION\n"+id(business)+"\n0\n");
        assertEquals(201,evidence.statusCode());
        var submitted = call(owner,"POST",base+"/verification-requests",
                Map.of("evidenceIds",java.util.List.of(id(evidence))),tag(business));
        String request = BusinessTest.QUEUE+"/"+id(submitted);
        var review = call(reviewer,"GET",request,null,null);
        assertEquals(200,call(reviewer,"GET","admin/evidence/"+id(evidence)+"/content",null,null).statusCode());
        assertEquals(200,call(reviewer,"POST",request+"/decision",BusinessTest.APPROVE,tag(review)).statusCode());
        var draft = call(owner,"POST",base+"/opportunities",Map.of("type","JOB","title","Evening kitchen assistant",
                "description","Assist with meal preparation","localityId",ListingTest.PLACE,"contentLanguage","en",
                "expiresAt",java.time.Instant.now().plusSeconds(86400).toString(),"details",ListingTest.JOB),null);
        assertEquals(201,draft.statusCode());
        String listing = "opportunities/"+id(draft);
        var pending = call(owner,"POST",listing+"/submit",null,tag(draft));
        assertEquals(200,call(reviewer,"POST","admin/"+listing+"/decision",ListingTest.PUBLISH,tag(pending)).statusCode());
        assertTrue(call(null,"GET","opportunities?q=kitchen&localityId="+ListingTest.PLACE,null,null).body().contains(id(draft)));
        return listing;
    }

    @Test
    void acceptedJobRequiresIndependentConfirmationsEvenAfterClosure() throws Exception {
        var owner = login("70");
        var seeker = login("71");
        var other = login("72");
        var listing = publish(owner,login("98"));
        var receipt = call(seeker,"POST",listing+"/applications",Map.of(),null);
        assertEquals(201,receipt.statusCode(),receipt.body());
        var id = json.readTree(receipt.body()).get("id").asString();
        String path = "applications/"+id;
        String outcome = path+"/outcome-confirmations/me";
        assertEquals(409,call(seeker,"PUT",outcome,YES,null).statusCode());
        var shortList = call(owner,"POST",path+"/status-changes",Map.of("to","SHORTLISTED"),tag(receipt));
        var accepted = call(owner,"POST",path+"/status-changes",Map.of("to","ACCEPTED"),tag(shortList));
        assertEquals(200,accepted.statusCode());
        var managed = call(owner,"GET",listing+"/management",null,null);
        assertEquals(200,call(owner,"POST",listing+"/close",Map.of("reason","Hired"),tag(managed)).statusCode());
        assertEquals(404,call(other,"PUT",outcome,YES,null).statusCode());
        assertEquals(422,call(owner,"PUT",outcome,Map.of("confirmed",false),null).statusCode());
        assertEquals(400,call(owner,"PUT",outcome,Map.of("confirmed",true,"party","SEEKER"),null).statusCode());
        var first = call(seeker,"PUT",outcome,YES,null);
        assertEquals(200,first.statusCode());
        assertTrue(json.readTree(first.body()).get("ownConfirmed").asBoolean());
        assertFalse(json.readTree(first.body()).get("bothConfirmed").asBoolean());
        assertTrue(json.readTree(first.body()).get("confirmedAt").isNull());
        assertEquals(first.body(),call(seeker,"PUT",outcome,YES,null).body());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM confirmed_outcome",Integer.class));
        assertFalse(json.readTree(call(owner,"GET",path,null,null).body()).at("/outcome/ownConfirmed").asBoolean());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> call(owner,"PUT",outcome,YES,null));
            var b = pool.submit(() -> call(owner,"PUT",outcome,YES,null));
            assertEquals(200,a.get().statusCode());
            assertEquals(a.get().body(),b.get().body());
            assertTrue(json.readTree(a.get().body()).get("bothConfirmed").asBoolean());
            assertFalse(json.readTree(a.get().body()).get("confirmedAt").isNull());
            assertEquals(json.readTree(a.get().body()),json.readTree(call(seeker,"GET",path,null,null).body()).get("outcome"));
        }
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM outcome_attestation",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM confirmed_outcome",Integer.class));
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE action='OUTCOME_ATTESTED'",Integer.class));
    }
}
