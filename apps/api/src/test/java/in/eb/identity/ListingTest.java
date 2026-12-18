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
}
