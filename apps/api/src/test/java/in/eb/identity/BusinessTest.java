package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class BusinessTest extends AccountHttpTest {
    static final String QUEUE = "admin/verification-requests";
    static final Map<String,String> PROFILE = Map.of("name", "Sample Kitchen", "category", "Food",
            "localityId", "10000000-0000-4000-8000-000000000001", "description", "Fresh meals in KPHB");
    static final Map<String,String> APPROVE = Map.of("decision","APPROVE","reason","Checked the sample");
    static final Map<String,String> REJECT = Map.of("decision","REJECT","reason","Clarify the business name");

    String tag(HttpResponse<String> response) { return response.headers().firstValue("ETag").orElseThrow(); }
    String id(HttpResponse<String> response) { return json.readTree(response.body()).get("id").asString(); }

    HttpResponse<String> create(Browser user) throws Exception {
        var response = call(user,"POST","businesses",PROFILE,null);
        assertEquals(201,response.statusCode(),response.body());
        return response;
    }

    HttpResponse<String> attach(Browser user, String id, String content) throws Exception {
        String body = "--eb\r\nContent-Disposition: form-data; name=\"kind\"\r\n\r\nSAMPLE_REGISTRATION\r\n"
                + "--eb\r\nContent-Disposition: form-data; name=\"file\"; filename=\"sample.txt\"\r\nContent-Type: text/plain"
                + "\r\n\r\n" + content + "\r\n--eb--\r\n";
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/businesses/" + id + "/evidence"))
                .header("Cookie",user.cookie()).header("X-CSRF-Token",user.csrf())
                .header("Content-Type","multipart/form-data; boundary=eb")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return http.send(request,HttpResponse.BodyHandlers.ofString());
    }

    String evidence(Browser user, String id, int version) throws Exception {
        var result = attach(user,id,"EB SAMPLE REGISTRATION\n" + id + "\n" + version + "\n");
        assertEquals(201,result.statusCode(),result.body());
        return id(result);
    }

    @Test
    void membershipIsScopedAndPatchRequiresCurrentVersion() throws Exception {
        var owner = login("10");
        var other = login("11");
        assertEquals(401,call(start(),"GET","me/businesses",null,null).statusCode());
        assertEquals(403,call(owner,"GET",QUEUE,null,null).statusCode());
        assertEquals(422,call(owner,"POST","businesses",Map.of("name","X"),null).statusCode());
        assertEquals(400,call(owner,"POST","businesses",Map.of("status","VERIFIED"),null).statusCode());
        var created = create(owner);
        var path = "businesses/" + id(created);
        var manage = path + "/management";
        create(other);
        assertTrue(call(owner,"GET","session",null,null).body().contains("OWNER"));
        assertEquals(404,call(other,"GET",manage,null,null).statusCode());
        assertEquals(404,call(other,"PATCH",manage,PROFILE,tag(created)).statusCode());
        assertEquals(404,call(other,"GET",path+"/verification-requests",null,null).statusCode());
        assertEquals(404,attach(other,id(created),"invalid").statusCode());
        assertEquals(404,call(null,"GET",path,null,null).statusCode());
        assertEquals(428,call(owner,"PATCH",manage,PROFILE,null).statusCode());
        assertEquals(422,call(owner,"PATCH",manage,Map.of("description","Call 123-456-7890"),tag(created)).statusCode());
        assertEquals(422,call(owner,"PATCH",manage,Map.of("localityId",UUID.randomUUID()),tag(created)).statusCode());
        var edit = call(owner,"PATCH",manage,Map.of("name","Changed"),tag(created));
        assertEquals(200,edit.statusCode(),edit.body());
        assertTrue(edit.body().contains("Fresh meals"));
        assertEquals(412,call(owner,"PATCH",manage,PROFILE,tag(created)).statusCode());
        create(owner);
        var first = call(owner,"GET","me/businesses?limit=1",null,null);
        var cursor = json.readTree(first.body()).get("nextCursor").asString();
        String next = "me/businesses?limit=1&cursor="+cursor;
        assertTrue(call(owner,"GET",next,null,null).body().contains(id(created)));
        assertEquals(400,call(other,"GET",next,null,null).statusCode());
        assertEquals(422,call(owner,"GET","me/businesses?limit=51",null,null).statusCode());
        jdbc.update("UPDATE business_owner SET ended_at=now() WHERE business_id=?::uuid",id(created));
        assertEquals(404,call(owner,"GET",manage,null,null).statusCode());
    }

    @Test
    void evidenceIsSyntheticScopedAndVersionBound() throws Exception {
        var owner=login("12");
        var created=create(owner);
        var another=create(owner);
        var id=id(created);
        var base="businesses/"+id;
        var path=base+"/verification-requests";
        assertEquals(422,attach(owner,id,"Unexpected document").statusCode());
        assertEquals(413,attach(owner,id,"A".repeat(513)).statusCode());
        var cross=Map.of("evidenceIds", List.of(evidence(owner,id(another),0)));
        assertEquals(422,call(owner,"POST",path,cross,tag(created)).statusCode());
        var submission=Map.of("evidenceIds",List.of(evidence(owner,id,0)));
        assertEquals(428,call(owner,"POST",path,submission,null).statusCode());
        var edit=call(owner,"PATCH",base+"/management",Map.of("name","Edited"),tag(created));
        assertEquals(412,call(owner,"POST",path,submission,tag(created)).statusCode());
        assertEquals(422,call(owner,"POST",path,submission,tag(edit)).statusCode());
        jdbc.update("UPDATE business SET status='SUSPENDED' WHERE id=?::uuid",id);
        assertEquals(409,call(owner,"POST",path,submission,tag(edit)).statusCode());
    }

    @Test
    void concurrentSubmissionsCreateOneRequestWithImmutableAuditAndScopedEvidence() throws Exception {
        var owner = login("15");
        var first = create(owner);
        var second = create(owner);
        String id = id(first);
        String path = "businesses/" + id + "/verification-requests";
        var submission = Map.of("evidenceIds", List.of(evidence(owner, id, 0)));
        String unrelated = evidence(owner, id(second), 0);
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> call(owner, "POST", path, submission, tag(first)).statusCode());
            var b = pool.submit(() -> call(owner, "POST", path, submission, tag(first)).statusCode());
            assertEquals(Set.of(201, 409), Set.of(a.get(), b.get()));
        }
        var history = json.readTree(call(owner, "GET", path, null, null).body()).get("items");
        assertEquals(1, history.size());
        String request = history.get(0).get("id").asString();
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () ->
            jdbc.update("INSERT INTO case_evidence VALUES (?::uuid,?::uuid,?::uuid)", id, request, unrelated));
        assertThrows(org.springframework.dao.DataAccessException.class, () ->
            jdbc.update("UPDATE audit_event SET action='CHANGED' WHERE subject_id=?::uuid", request));
        assertEquals(1, jdbc.queryForObject("""
            SELECT count(*) FROM audit_event WHERE action='REQUEST_CREATED' AND subject_id=?::uuid
            """, Integer.class, request));
    }

    @Test
    void reviewerCannotActOnTheirOwnSubmission() throws Exception {
        var admin = login("98");
        var business = create(admin);
        String id = id(business);
        var file = evidence(admin,id,0);
        var request = call(admin,"POST","businesses/"+id+"/verification-requests",
                Map.of("evidenceIds",List.of(file)),tag(business));
        assertEquals(201,request.statusCode(),request.body());
        assertFalse(call(admin,"GET",QUEUE,null,null).body().contains(id));
        String path=QUEUE+"/"+id(request);
        assertEquals(404,call(admin,"GET",path,null,null).statusCode());
        assertEquals(404,call(admin,"POST",path+"/decision",APPROVE,"bad").statusCode());
        assertEquals(404,call(admin,"GET","admin/evidence/"+file+"/content",null,null).statusCode());
    }

    @Test
    void rejectCorrectResubmitAndRaceTwoIndependentReviewers() throws Exception {
        var owner=login("13");
        var admin=login("98");
        var second=login("14");
        jdbc.update("INSERT INTO account_role VALUES (?::uuid,'ADMIN')",id(call(second,"GET","me",null,null)));
        var business=create(owner);
        String id=id(business), base="businesses/"+id, manage=base+"/management", path=base+"/verification-requests";
        String file=evidence(owner,id,0);
        var submission=Map.of("evidenceIds",List.of(file));
        String content="admin/evidence/"+file+"/content";
        assertEquals(404,call(admin,"GET",content,null,null).statusCode());
        var request=call(owner,"POST",path,submission,tag(business));
        assertEquals(201,request.statusCode(),request.body());
        var duplicate=call(owner,"POST",path,submission,tag(business));
        assertEquals(409,duplicate.statusCode());
        assertTrue(duplicate.body().contains(id(request)));
        var pending=call(owner,"GET",manage,null,null);
        assertEquals(409,call(owner,"PATCH",manage,PROFILE,tag(pending)).statusCode());
        assertEquals(403,call(owner,"GET",content,null,null).statusCode());
        assertTrue(call(admin,"GET",QUEUE,null,null).body().contains(id(request)));
        var detail=QUEUE+"/"+id(request);
        var review=call(admin,"GET",detail,null,null);
        assertTrue(review.body().contains(file));
        assertFalse(review.body().contains("objectKey"));
        assertEquals(409,call(admin,"POST",detail+"/decision",APPROVE,tag(review)).statusCode());
        var sample=call(admin,"GET",content,null,null);
        assertTrue(sample.body().contains("EB SAMPLE REGISTRATION"));
        assertTrue(sample.headers().firstValue("Content-Disposition").orElseThrow().contains("attachment"));
        var decide=detail+"/decision";
        assertEquals(428,call(admin,"POST",decide,REJECT,null).statusCode());
        assertEquals(422,call(admin,"POST",decide,Map.of("decision","APPROVE","reason"," "),tag(review)).statusCode());
        assertEquals(422,call(admin,"POST",decide,Map.of("decision","REJECT","reason","bad\0value"),tag(review)).statusCode());
        assertEquals(200,call(admin,"POST",decide,REJECT,tag(review)).statusCode());
        assertEquals(404,call(admin,"GET",content,null,null).statusCode());
        assertEquals(404,call(null,"GET",base,null,null).statusCode());
        assertTrue(call(owner,"GET",path,null,null).body().contains("Clarify"));
        var rejected=call(owner,"GET",manage,null,null);
        var edit=call(owner,"PATCH",manage,Map.of("name","Sample Dosa Kitchen"),tag(rejected));
        assertEquals(422,call(owner,"POST",path,submission,tag(edit)).statusCode());
        var fresh=evidence(owner,id,3);
        var next=call(owner,"POST",path,Map.of("evidenceIds",List.of(fresh)),tag(edit));
        String secondDetail=QUEUE+"/"+id(next);
        var version=tag(call(admin,"GET",secondDetail,null,null));
        call(admin,"GET","admin/evidence/"+fresh+"/content",null,null);
        call(second,"GET","admin/evidence/"+fresh+"/content",null,null);
        try (var pool=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var a=pool.submit(() -> call(admin,"POST",secondDetail+"/decision",APPROVE,version).statusCode());
            var b=pool.submit(() -> call(second,"POST",secondDetail+"/decision",APPROVE,version).statusCode());
            assertEquals(Set.of(200,412),Set.of(a.get(),b.get()));
        }
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE action='REQUEST_DECIDED' AND subject_id=?::uuid",Integer.class,id(next)));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE action='EVIDENCE_READ' AND subject_id=?::uuid",Integer.class,file));
        var published=call(null,"GET",base,null,null);
        assertEquals(200,published.statusCode());
        assertTrue(published.body().contains("Sample Dosa Kitchen"));
        assertFalse(published.body().contains("Checked"));
        assertFalse(published.body().contains(file));
        var verified=call(owner,"GET",manage,null,null);
        assertEquals(200,call(owner,"PATCH",manage,PROFILE,tag(verified)).statusCode());
        assertEquals(404,call(null,"GET",base,null,null).statusCode());
        assertTrue(call(admin,"GET",secondDetail,null,null).body().contains("Sample Dosa Kitchen"));
    }
}
