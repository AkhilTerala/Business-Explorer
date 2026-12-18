package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ContactTest extends AccountHttpTest {
    static final Map<String,Object> GRANT = Map.of("granted",true,"noticeVersion","phone-introduction-v1");
    String tag(HttpResponse<String> r) { return r.headers().firstValue("ETag").orElseThrow(); }

    String apply(Browser user, int number) throws Exception {
        var result = call(user,"POST",ApplicationTest.ROOT+number+"/applications",Map.of(),null);
        assertEquals(201,result.statusCode());
        return "applications/" + json.readTree(result.body()).get("id").asString();
    }

    @Test
    void onlyTheCurrentOwnerWithAnExplicitGrantCanRevealAndEveryRevealIsAudited() throws Exception {
        var user = login("45");
        var owner = login("97");
        var other = login("98");
        var app = apply(user,1);
        var consent = app+"/contact-consent";
        var contact = app+"/contact";
        assertEquals(404,call(owner,"GET",consent,null,null).statusCode());
        assertEquals(404,call(other,"GET",contact,null,null).statusCode());
        assertEquals(403,call(owner,"GET",contact,null,null).statusCode());
        var initial = call(user,"GET",consent,null,null);
        assertFalse(json.readTree(initial.body()).get("granted").asBoolean());
        assertEquals("+12025550145",json.readTree(initial.body()).get("phone").asString());
        assertEquals(428,call(user,"PUT",consent,GRANT,null).statusCode());
        assertEquals(422,call(user,"PUT",consent,Map.of("granted",true,"noticeVersion","old"),tag(initial)).statusCode());
        assertEquals(422,call(user,"PUT",consent,Map.of("granted",false,"noticeVersion","phone-introduction-v1"),tag(initial)).statusCode());
        assertEquals(412,call(user,"PUT",consent,GRANT,tag(call(user,"GET",app,null,null))).statusCode());
        var grant = call(user,"PUT",consent,GRANT,tag(initial));
        assertEquals(200,grant.statusCode());
        assertEquals(tag(grant),tag(call(user,"PUT",consent,GRANT,tag(grant))));
        assertEquals(403,call(user,"GET",contact,null,null).statusCode());
        assertEquals(403,call(owner,"GET",apply(user,2)+"/contact",null,null).statusCode());
        for (int i=0;i<2;i++) {
            var result = call(owner,"GET",contact,null,null);
            assertEquals(200,result.statusCode(),result.body());
            assertEquals(json.valueToTree(Map.of("phone","+12025550145")),json.readTree(result.body()));
        }
        for (var route : new String[] {app,ApplicationTest.JOB,"me/notifications"})
            assertFalse(call(owner,"GET",route,null,null).body().contains("+1202"));
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE action='CONTACT_REVEALED' AND subject_id=?::uuid",
                Integer.class,app.substring("applications/".length())));
        var revoked = call(user,"DELETE",consent,null,tag(grant));
        assertEquals(204,revoked.statusCode());
        assertEquals(412,call(user,"PUT",consent,GRANT,tag(grant)).statusCode());
        assertEquals(403,call(owner,"GET",contact,null,null).statusCode());
        assertEquals(204,call(user,"DELETE",consent,null,tag(revoked)).statusCode());
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM contact_consent_event WHERE application_id=?::uuid",
                Integer.class,app.substring("applications/".length())));
    }

    @Test
    void rejectionBlocksFurtherRevealsAndCannotPreventRevocation() throws Exception {
        var user = login("46");
        var owner = login("97");
        var app = apply(user,3);
        String consent = app+"/contact-consent";
        var initial = call(user,"GET",consent,null,null);
        var grant = call(user,"PUT",consent,GRANT,tag(initial));
        var current = call(owner,"GET",app,null,null);
        var decision = call(owner,"POST",app+"/status-changes",Map.of("to","REJECTED"),tag(current));
        assertEquals(200,decision.statusCode());
        assertEquals(403,call(owner,"GET",app+"/contact",null,null).statusCode());
        assertEquals(204,call(user,"DELETE",consent,null,tag(grant)).statusCode());
        var off = call(user,"GET",consent,null,null);
        assertEquals(409,call(user,"PUT",consent,GRANT,tag(off)).statusCode());
    }

    @Test
    void revokeIsSerializedWithDisclosureAndStandingAndMembershipAreRechecked() throws Exception {
        var user = login("47");
        var owner = login("97");
        var app = apply(user,4);
        var consent = app+"/contact-consent";
        var grant = call(user,"PUT",consent,GRANT,tag(call(user,"GET",consent,null,null)));
        String contact = app+"/contact";
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var reveal = pool.submit(() -> call(owner,"GET",contact,null,null).statusCode());
            var revoke = pool.submit(() -> call(user,"DELETE",consent,null,tag(grant)).statusCode());
            assertEquals(204,revoke.get());
            assertTrue(java.util.Set.of(200,403).contains(reveal.get()));
        }
        assertEquals(403,call(owner,"GET",contact,null,null).statusCode());
        assertEquals(200,call(user,"PUT",consent,GRANT,tag(call(user,"GET",consent,null,null))).statusCode());
        var business = json.readTree(call(user,"GET",app,null,null).body()).at("/application/businessId").asString();
        jdbc.update("UPDATE business SET status='SUSPENDED' WHERE id=?::uuid",business);
        assertEquals(403,call(owner,"GET",contact,null,null).statusCode());
        jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid",business);
        jdbc.update("UPDATE business_owner SET ended_at=now() WHERE business_id=?::uuid",business);
        assertEquals(404,call(owner,"GET",contact,null,null).statusCode());
    }
}
