package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ReportTest extends AccountHttpTest {
    private static final String OFFER="30000000-0000-4000-8000-000000000001";
    private static final String BUSINESS="20000000-0000-4000-8000-000000000004";
    private static final String PRIVATE="Private example";
    private static final String STAFF="Internal investigation";
    private static final String OWNER="Terms require a deposit";

    String tag(HttpResponse<String> r) { return r.headers().firstValue("ETag").orElseThrow(); }
    Map<String,String> complaint(boolean business) {
        return Map.of("targetType",business?"BUSINESS":"OPPORTUNITY","targetId",business?BUSINESS:OFFER,
                "reason","DEPOSIT","description",PRIVATE);
    }

    @Test
    void privateCaseEnforcesOnlyAfterIndependentCurrentReview() throws Exception {
        var seeker=login("40");
        var other=login("41");
        var owner=login("97");
        var reviewer=login("98");
        assertEquals(401,call(start(),"POST","reports",complaint(false),null).statusCode());
        assertEquals(403,call(seeker,"GET","admin/reports",null,null).statusCode());
        var bad=new HashMap<>(complaint(false));
        bad.put("description","x".repeat(1001));
        assertEquals(422,call(seeker,"POST","reports",bad,null).statusCode());
        bad.put("description","");
        bad.put("targetId",UUID.randomUUID().toString());
        assertEquals(404,call(seeker,"POST","reports",bad,null).statusCode());
        var filed=call(seeker,"POST","reports",complaint(false),null);
        assertEquals(201,filed.statusCode(),filed.body());
        assertFalse(filed.body().contains(PRIVATE));
        assertEquals(409,call(seeker,"POST","reports",complaint(false),null).statusCode());
        var id=json.readTree(filed.body()).get("id").asString();
        var path="admin/reports/"+id;
        assertFalse(call(other,"GET","me/reports",null,null).body().contains(id));
        assertEquals(403,call(owner,"GET",path,null,null).statusCode());
        var queue=call(reviewer,"GET","admin/reports",null,null);
        assertTrue(queue.body().contains(id));
        assertFalse(queue.body().contains(PRIVATE));
        var item=call(reviewer,"GET",path,null,null);
        assertTrue(item.body().contains(PRIVATE));
        assertFalse(item.body().contains("reporter"));
        var decision=new HashMap<>(Map.of("disposition","SUBSTANTIATED","reason",STAFF,"action","CLOSE_LISTING",
                "ownerReason",OWNER,"targetTag","stale"));
        assertEquals(428,call(reviewer,"POST",path+"/resolve",decision,null).statusCode());
        assertEquals(412,call(reviewer,"POST",path+"/resolve",decision,tag(item)).statusCode());
        assertEquals(tag(item),tag(call(reviewer,"GET",path,null,null)));
        decision.put("targetTag",tag(call(reviewer,"GET","admin/opportunities/"+OFFER,null,null)));
        try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var a=pool.submit(()->call(reviewer,"POST",path+"/resolve",decision,tag(item)).statusCode());
            var b=pool.submit(()->call(reviewer,"POST",path+"/resolve",decision,tag(item)).statusCode());
            assertEquals(Set.of(200,412),Set.of(a.get(),b.get()));
        }
        assertEquals(404,call(null,"GET","opportunities/"+OFFER,null,null).statusCode());
        var shared=call(owner,"GET","opportunities/"+OFFER+"/management",null,null).body();
        assertTrue(shared.contains(OWNER));
        assertFalse(shared.contains(PRIVATE) || shared.contains(STAFF));
        var mine=call(seeker,"GET","me/reports",null,null).body();
        assertTrue(mine.contains("RESOLVED") && mine.contains("SUBSTANTIATED"));
        assertFalse(mine.contains(PRIVATE) || mine.contains(STAFF));
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM audit_event e JOIN report r USING(request_id) WHERE r.id=?::uuid",Integer.class,id));
    }

    @Test
    void suspensionHidesOffersAndBlocksNewApplicationsAndEdits() throws Exception {
        var actor=login("42");
        var owner=login("97");
        var staff=login("98");
        var listing="opportunities/30000000-0000-4000-8000-000000000004";
        var receipt=call(actor,"POST",listing+"/applications",Map.of(),null);
        assertEquals(201,receipt.statusCode(),receipt.body());
        var report=call(actor,"POST","reports",complaint(true),null);
        assertEquals(201,report.statusCode());
        var path="admin/reports/"+json.readTree(report.body()).get("id").asString();
        var item=call(staff,"GET",path,null,null);
        var target=call(staff,"GET","admin/businesses/"+BUSINESS,null,null);
        var response=call(staff,"POST",path+"/resolve",Map.of("disposition","SUBSTANTIATED","reason",STAFF,
                "action","SUSPEND_BUSINESS","ownerReason",OWNER,"targetTag",tag(target)),tag(item));
        assertEquals(200,response.statusCode(),response.body());
        assertEquals(404,call(null,"GET",listing,null,null).statusCode());
        assertEquals(404,call(null,"GET","businesses/"+BUSINESS,null,null).statusCode());
        assertEquals(409,call(login("43"),"POST",listing+"/applications",Map.of(),null).statusCode());
        assertEquals(200,call(actor,"GET","applications/"+json.readTree(receipt.body()).get("id").asString(),null,null).statusCode());
        var managed=call(owner,"GET","businesses/"+BUSINESS+"/management",null,null);
        assertTrue(managed.body().contains(OWNER));
        assertEquals(409,call(owner,"PATCH","businesses/"+BUSINESS+"/management",Map.of("name","Changed"),tag(managed)).statusCode());
        assertEquals(412,call(staff,"POST","admin/businesses/"+BUSINESS+"/suspend",Map.of("reason",OWNER),tag(target)).statusCode());
    }
}
