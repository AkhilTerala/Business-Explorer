package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class ListingTest extends AccountHttpTest {
    static final String PLACE = "10000000-0000-4000-8000-000000000001";
    static final Map<String,Long> PAY = Map.of("minPaise",1250500L,"maxPaise",1399000L);
    static final Map<String,Object> JOB = Map.of("employmentType","PART_TIME","pay",PAY,"payPeriod","MONTH",
            "workHours","Evenings","skills",List.of("Baking","Service"));

    String id(HttpResponse<String> r) { return json.readTree(r.body()).get("id").asString(); }
    String tag(HttpResponse<String> r) { return r.headers().firstValue("ETag").orElseThrow(); }

    String register(Browser actor) throws Exception {
        return id(call(actor,"POST","businesses",BusinessTest.PROFILE,null));
    }

    Map<String,Object> draft(String type, Object terms) {
        return new HashMap<>(Map.of("type",type,"title","Sample counter assistant","description","Serve fresh bread",
                "localityId",PLACE,"contentLanguage","en","expiresAt",Instant.now().plusSeconds(86400).toString(),
                "details",terms));
    }

    @Test
    void draftsArePrivateVersionedAndScopedToMembership() throws Exception {
        var owner=login("21");
        var other=login("22");
        var path="businesses/"+register(owner)+"/opportunities";
        assertEquals(401,call(start(),"GET",path,null,null).statusCode());
        assertEquals(404,call(other,"POST",path,draft("JOB",JOB),null).statusCode());
        var created=call(owner,"POST",path,draft("JOB",Map.of()),null);
        assertEquals(201,created.statusCode(),created.body());
        String listing="opportunities/"+id(created), manage=listing+"/management";
        assertEquals(404,call(null,"GET",listing,null,null).statusCode());
        assertEquals(404,call(other,"GET",manage,null,null).statusCode());
        assertEquals(404,call(other,"PATCH",manage,Map.of("details",JOB),tag(created)).statusCode());
        assertEquals(428,call(owner,"PATCH",manage,Map.of("details",JOB),null).statusCode());
        assertEquals(422,call(owner,"PATCH",manage,Map.of("type","FRANCHISE"),tag(created)).statusCode());
        var edit=call(owner,"PATCH",manage,Map.of("details",JOB),tag(created));
        assertEquals(200,edit.statusCode(),edit.body());
        assertEquals(412,call(owner,"PATCH",manage,Map.of("title","Stale"),tag(created)).statusCode());
        assertEquals(200,call(owner,"PATCH",manage,Map.of("title","Updated"),tag(edit)).statusCode());
        var data=json.readTree(call(owner,"GET",manage,null,null).body());
        assertEquals("Updated",data.get("title").asString());
        assertEquals("Baking",data.at("/details/skills/0").asString());
        assertEquals(1250500,data.at("/details/pay/minPaise").asLong());
        assertEquals("DRAFT",data.get("status").asString());
        assertEquals(201,call(owner,"POST",path,draft("PARTNERSHIP",Map.of("role","Co-owner",
                "capital",Map.of("minPaise",0,"maxPaise",0))),null).statusCode());
        assertEquals(201,call(owner,"POST",path,draft("FRANCHISE",Map.of("investment",PAY)),null).statusCode());
        var page=json.readTree(call(owner,"GET",path+"?limit=2",null,null).body());
        assertEquals(2,page.get("items").size());
        var next=path+"?cursor="+page.get("nextCursor").asString();
        assertTrue(call(owner,"GET",next,null,null).body().contains(id(created)));
    }

    @Test
    void rejectsUnknownTermsBadMoneyAndExpiredDeadlines() throws Exception {
        var owner=login("23");
        var path="businesses/"+register(owner)+"/opportunities";
        for (var terms : List.of(Map.of("role","Partner"),Map.of("pay",Map.of("minPaise",0,"maxPaise",1)),
                Map.of("pay",Map.of("minPaise",2,"maxPaise",1)), Map.of("pay",Map.of("minPaise",1.5,"maxPaise",4)),
                Map.of("skills",List.of("  ")), Map.of("payPeriod","YEAR"))) {
            assertEquals(422,call(owner,"POST",path,draft("JOB",terms),null).statusCode(),terms.toString());
        }
        var expired=draft("JOB",JOB);
        expired.put("expiresAt","2000-01-01T00:00:00Z");
        assertEquals(422,call(owner,"POST",path,expired,null).statusCode());
        assertEquals(400,call(owner,"POST",path,Map.of("status","PUBLISHED"),null).statusCode());
        assertEquals(0,json.readTree(call(owner,"GET",path,null,null).body()).get("items").size());
    }

    static final String ADMIN = "admin/opportunities";
    static final Map<String,String> PUBLISH = Map.of("decision","PUBLISH","reason","Approved sample terms");
    static final Map<String,String> RETURN = Map.of("decision","RETURN","reason","Explain the hours");

    String verified(Browser owner) throws Exception {
        var business = register(owner);
        jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid",business);
        return business;
    }

    @Test
    void jobRequiresVerificationAndIndependentReviewBeforeItCanGoLive() throws Exception {
        var owner=login("24");
        var admin=login("98");
        var business=register(owner);
        String list="businesses/"+business+"/opportunities";
        var created=call(owner,"POST",list,draft("JOB",Map.of()),null);
        String base="opportunities/"+id(created), management=base+"/management", submit=base+"/submit";
        assertEquals(409,call(owner,"POST",submit,null,tag(created)).statusCode());
        jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid",business);
        assertEquals(422,call(owner,"POST",submit,null,tag(created)).statusCode());
        var edit=call(owner,"PATCH",management,Map.of("details",JOB),tag(created));
        assertEquals(428,call(owner,"POST",submit,null,null).statusCode());
        var pending=call(owner,"POST",submit,null,tag(edit));
        assertEquals(200,pending.statusCode(),pending.body());
        assertEquals(412,call(owner,"POST",submit,null,tag(edit)).statusCode());
        assertEquals(409,call(owner,"PATCH",management,Map.of("title","Changed"),tag(pending)).statusCode());
        assertEquals(404,call(null,"GET",base,null,null).statusCode());
        assertEquals(403,call(owner,"GET",ADMIN,null,null).statusCode());
        assertTrue(call(admin,"GET",ADMIN,null,null).body().contains(id(created)));
        String review="admin/"+base, decision=review+"/decision";
        var detail=call(admin,"GET",review,null,null);
        assertEquals(200,call(admin,"POST",decision,RETURN,tag(detail)).statusCode());
        var returned=call(owner,"GET",management,null,null);
        assertTrue(returned.body().contains("Explain the hours"));
        var corrected=call(owner,"PATCH",management,Map.of("title","Evening baker"),tag(returned));
        var resubmitted=call(owner,"POST",submit,null,tag(corrected));
        assertEquals(412,call(admin,"POST",decision,PUBLISH,tag(detail)).statusCode());
        jdbc.update("UPDATE business SET status='SUSPENDED' WHERE id=?::uuid",business);
        assertEquals(409,call(admin,"POST",decision,PUBLISH,tag(resubmitted)).statusCode());
        jdbc.update("UPDATE business SET status='VERIFIED' WHERE id=?::uuid",business);
        var published=call(admin,"POST",decision,PUBLISH,tag(resubmitted));
        assertEquals(200,published.statusCode(),published.body());
        var guest=call(null,"GET",base,null,null);
        assertEquals(200,guest.statusCode());
        assertTrue(guest.body().contains("Evening baker"));
        assertFalse(guest.body().contains("Approved sample terms"));
        assertEquals(409,call(owner,"PATCH",management,Map.of("title","Late change"),tag(published)).statusCode());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM listing_review WHERE public_terms IS NOT NULL AND opportunity_id=?::uuid",Integer.class,id(created)));
    }

    @Test
    void independentReviewerAndSafetyRulesApplyToPartnerships() throws Exception {
        var admin=login("98");
        String list="businesses/"+verified(admin)+"/opportunities";
        var terms=Map.of("capital",Map.of("minPaise",0,"maxPaise",0),"ownershipTerms","Proposed 25% share",
                "profitTerms","Quarterly distribution","role","Shop manager");
        var input=draft("PARTNERSHIP",terms);
        input.put("description","Guaranteed returns");
        var created=call(admin,"POST",list,input,null);
        String base="opportunities/"+id(created);
        assertEquals(422,call(admin,"POST",base+"/submit",null,tag(created)).statusCode());
        var corrected=call(admin,"PATCH",base+"/management",Map.of("description","Operate the shop"),tag(created));
        var pending=call(admin,"POST",base+"/submit",null,tag(corrected));
        assertEquals(200,pending.statusCode());
        assertFalse(call(admin,"GET",ADMIN,null,null).body().contains(id(created)));
        assertEquals(404,call(admin,"POST","admin/"+base+"/decision",PUBLISH,tag(pending)).statusCode());
    }

    @Test
    void franchiseNeedsFreshScopedPrivateAuthorizationAndInspection() throws Exception {
        var owner=login("25");
        var admin=login("98");
        String business=verified(owner);
        var sample=attach(owner,business,"SAMPLE_FRANCHISE","EB SAMPLE FRANCHISE\n"+business+"\n0\n");
        assertEquals(201,sample.statusCode(),sample.body());
        String file=id(sample);
        var input=draft("FRANCHISE",Map.of("investment",PAY,"authorizationSummary","One sample outlet",
                "authorizationEvidenceId",file));
        assertEquals(422,call(owner,"POST","businesses/"+verified(owner)+"/opportunities",input,null).statusCode());
        var created=call(owner,"POST","businesses/"+business+"/opportunities",input,null);
        assertEquals(201,created.statusCode(),created.body());
        String base="opportunities/"+id(created), decision="admin/"+base+"/decision";
        var pending=call(owner,"POST",base+"/submit",null,tag(created));
        assertEquals(200,pending.statusCode(),pending.body());
        String content="admin/evidence/"+file+"/content";
        assertEquals(409,call(admin,"POST",decision,PUBLISH,tag(pending)).statusCode());
        assertEquals(200,call(admin,"GET",content,null,null).statusCode());
        assertEquals(200,call(admin,"POST",decision,PUBLISH,tag(pending)).statusCode());
        assertEquals(404,call(admin,"GET",content,null,null).statusCode());
        var publicView=call(null,"GET",base,null,null);
        assertTrue(publicView.body().contains("One sample outlet"));
        assertFalse(publicView.body().contains(file));
        assertFalse(jdbc.queryForObject("SELECT public_terms::text FROM listing_review WHERE opportunity_id=?::uuid",
                String.class,id(created)).contains(file));
    }

    private Browser moderator(String suffix) throws Exception {
        var admin=login(suffix);
        jdbc.update("INSERT INTO account_role VALUES (?::uuid,'ADMIN')",id(call(admin,"GET","me",null,null)));
        return admin;
    }

    private HttpResponse<String> pendingJob(Browser owner, String business) throws Exception {
        var draft=call(owner,"POST","businesses/"+business+"/opportunities",draft("JOB",JOB),null);
        var pending=call(owner,"POST","opportunities/"+id(draft)+"/submit",null,tag(draft));
        assertEquals(200,pending.statusCode(),pending.body());
        return pending;
    }

    @Test
    void suspensionAndPublicationSerializeWithoutLeavingPublicSupply() throws Exception {
        var owner=login("31");
        var admin=moderator("32");
        var business=verified(owner);
        var pending=pendingJob(owner,business);
        var listing=id(pending);
        var path="admin/businesses/"+business;
        var details=call(admin,"GET",path,null,null);
        boolean published;
        try (var pool=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var decision=pool.submit(() -> call(admin,"POST",ADMIN+"/"+listing+"/decision",PUBLISH,tag(pending)));
            var suspension=pool.submit(() -> call(admin,"POST",path+"/suspend",Map.of("reason","Review required"),tag(details)));
            assertEquals(200,suspension.get().statusCode(),suspension.get().body());
            var result=decision.get();
            published=result.statusCode()==200;
            if (!published) {
                assertEquals(409,result.statusCode(),result.body());
                assertEquals("VERIFICATION_REQUIRED",json.readTree(result.body()).get("code").asString());
            }
        }
        assertEquals(404,call(null,"GET","opportunities/"+listing,null,null).statusCode());
        assertEquals(published ? "PUBLISHED" : "PENDING",jdbc.queryForObject(
                "SELECT status FROM opportunity WHERE id=?::uuid",String.class,listing));
        assertEquals(published ? 1 : 0,jdbc.queryForObject(
                "SELECT count(*) FROM listing_review WHERE opportunity_id=?::uuid AND public_terms IS NOT NULL",Integer.class,listing));
        assertEquals(published ? 1 : 0,jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE subject_id=?::uuid AND action='LISTING_REVIEWED'",Integer.class,listing));
        assertEquals(1,jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE subject_id=?::uuid AND action='BUSINESS_SUSPENDED'",Integer.class,business));
    }

    @Test
    void deadlineBetweenPublishingAndCapturingTermsRollsBackTheEntireDecision() throws Exception {
        var owner=login("33");
        var admin=moderator("34");
        var pending=pendingJob(owner,verified(owner));
        String listing=id(pending), path=ADMIN+"/"+listing+"/decision";
        // Move the deadline exactly to the first statement boundary in this disposable schema.
        jdbc.execute("""
            CREATE FUNCTION at_deadline() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN
                NEW.published_at := statement_timestamp() - interval '1 second';
                NEW.expires_at := statement_timestamp();
                RETURN NEW;
            END $$
            """);
        jdbc.execute("""
            CREATE TRIGGER publication_deadline BEFORE UPDATE ON opportunity
            FOR EACH ROW WHEN (NEW.status='PUBLISHED' AND NEW.id='%s') EXECUTE FUNCTION at_deadline()
            """.formatted(UUID.fromString(listing)));
        try {
            var result=call(admin,"POST",path,PUBLISH,tag(pending));
            assertEquals(409,result.statusCode(),result.body());
            assertEquals("DEADLINE_PASSED",json.readTree(result.body()).get("code").asString());
        } finally {
            jdbc.execute("DROP TRIGGER publication_deadline ON opportunity");
        }
        var current=call(admin,"GET",ADMIN+"/"+listing,null,null);
        assertEquals(tag(pending),tag(current));
        assertEquals("PENDING",json.readTree(current.body()).get("status").asString());
        assertEquals(1,jdbc.queryForObject("""
            SELECT count(*) FROM listing_review WHERE opportunity_id=?::uuid AND decision IS NULL AND public_terms IS NULL
            """,Integer.class,listing));
        assertEquals(0,jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE subject_id=?::uuid AND action='LISTING_REVIEWED'",Integer.class,listing));
        assertEquals(200,call(admin,"POST",path,RETURN,tag(current)).statusCode());
    }

    private HttpResponse<String> publishJob(Browser owner, Browser admin, String business) throws Exception {
        var pending=pendingJob(owner,business);
        var result=call(admin,"POST",ADMIN+"/"+id(pending)+"/decision",PUBLISH,tag(pending));
        assertEquals(200,result.statusCode(),result.body());
        return result;
    }

    @Test
    void closureIsPrivateTerminalAndSerializedAcrossOwnerAndModerator() throws Exception {
        var owner=login("26");
        var admin=moderator("27");
        var business=verified(owner);
        var listing=publishJob(owner,admin,business);
        var reason=Map.of("reason","Position filled");
        var base="opportunities/"+id(listing);
        assertTrue(call(admin,"GET",ADMIN+"?status=PUBLISHED",null,null).body().contains(id(listing)));
        assertEquals(403,call(owner,"POST","admin/"+base+"/close",reason,tag(listing)).statusCode());
        assertEquals(404,call(login("28"),"POST",base+"/close",reason,tag(listing)).statusCode());
        assertEquals(428,call(owner,"POST",base+"/close",reason,null).statusCode());
        assertEquals(422,call(owner,"POST",base+"/close",Map.of("reason"," "),tag(listing)).statusCode());
        try (var pool=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var a=pool.submit(() -> call(owner,"POST",base+"/close",reason,tag(listing)).statusCode());
            var b=pool.submit(() -> call(admin,"POST","admin/"+base+"/close",reason,tag(listing)).statusCode());
            assertEquals(Set.of(200,412), Set.of(a.get(),b.get()));
        }
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE subject_id=?::uuid AND to_status='CLOSED'",
                Integer.class,id(listing)));
        var closed=call(owner,"GET",base+"/management",null,null);
        assertTrue(closed.body().contains("Position filled"));
        assertEquals(409,call(owner,"POST",base+"/submit",null,tag(closed)).statusCode());
        assertEquals(404,call(null,"GET",base,null,null).statusCode());
        assertFalse(call(null,"GET","opportunities?businessId="+business,null,null).body().contains(id(listing)));
        var second=publishJob(owner,admin,business);
        var removed=call(admin,"POST",ADMIN+"/"+id(second)+"/close",Map.of("reason","Terms changed"),tag(second));
        assertEquals(200,removed.statusCode());
        assertEquals(404,call(null,"GET","opportunities/"+id(second),null,null).statusCode());
    }

    @Test
    void deadlineIsImmediateAndTheWorkerRecordsItOnce(
            @org.springframework.beans.factory.annotation.Autowired in.eb.opportunities.ListingExpiry expiry) throws Exception {
        var owner=login("29");
        var admin=moderator("30");
        var listing=publishJob(owner,admin,verified(owner));
        String id=id(listing), base="opportunities/"+id;
        jdbc.update("""
            UPDATE opportunity SET published_at=now()-interval '2 hours',expires_at=now()-interval '1 minute'
            WHERE id=?::uuid
            """,id);
        assertEquals(404,call(null,"GET",base,null,null).statusCode());
        assertTrue(call(owner,"GET",base+"/management",null,null).body().contains("EXPIRED"));
        assertEquals(409,call(owner,"POST",base+"/close",Map.of("reason","Too late"),tag(listing)).statusCode());
        expiry.expireBatch();
        expiry.expireBatch();
        assertEquals("EXPIRED",jdbc.queryForObject("SELECT status FROM opportunity WHERE id=?::uuid",String.class,id));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE subject_id=?::uuid AND action='LISTING_EXPIRED'",
                Integer.class,id));
    }
}
