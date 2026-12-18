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
}
