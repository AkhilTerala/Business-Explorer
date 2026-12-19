package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class AccessTest extends AccountHttpTest {
    private static final String ACCOUNTS="admin/accounts";
    private static final String HISTORY="admin/audit-events";
    private static final Map<String,String> STOP=Map.of("status","SUSPENDED","reason","FRAUD");
    private static final Map<String,String> RESTORE=Map.of("status","ACTIVE","reason","REVIEW_CLEARED");

    String tag(HttpResponse<String> response) { return response.headers().firstValue("ETag").orElseThrow(); }

    String id(Browser user) throws Exception {
        return json.readTree(call(user,"GET","me",null,null).body()).get("id").asString();
    }

    @Test
    void directoryAndMutationsExcludeStaffAndPrivateFields() throws Exception {
        var staff=login("98");
        var user=login("51");
        String self=ACCOUNTS+"/"+id(staff);
        String account=ACCOUNTS+"/"+id(user);
        assertEquals(401,call(null,"GET",ACCOUNTS,null,null).statusCode());
        assertEquals(403,call(user,"GET",ACCOUNTS,null,null).statusCode());
        assertEquals(403,call(user,"GET",HISTORY,null,null).statusCode());
        assertEquals(404,call(staff,"GET",self,null,null).statusCode());
        assertEquals(404,call(staff,"POST",self+"/status-changes",STOP,null).statusCode());
        var directory=call(staff,"GET",ACCOUNTS+"?limit=1",null,null);
        assertEquals(200,directory.statusCode(),directory.body());
        var cursor=json.readTree(directory.body()).get("nextCursor").asString();
        assertEquals(400,call(staff,"GET",ACCOUNTS+"?status=SUSPENDED&cursor="+cursor,null,null).statusCode());
        var profile=call(staff,"GET",account,null,null);
        var body=json.readTree(profile.body());
        assertEquals(5,body.size());
        assertFalse(body.has("phone") || body.has("skills") || body.has("displayName"));
        String path=account+"/status-changes";
        assertEquals(403,call(user,"POST",path,STOP,tag(profile)).statusCode());
        assertEquals(403,call(new Browser(staff.cookie(),"wrong"),"POST",path,STOP,tag(profile)).statusCode());
        assertEquals(428,call(staff,"POST",path,STOP,null).statusCode());
        assertEquals(422,call(staff,"POST",path,Map.of("status","SUSPENDED","reason","REVIEW_CLEARED"),tag(profile)).statusCode());
        assertEquals(409,call(staff,"POST",path,RESTORE,tag(profile)).statusCode());
    }

    @Test
    void suspensionRevokesAllCookiesAndRestorationRequiresNewCode() throws Exception {
        var staff=login("98");
        var user=login("52");
        var second=login("52");
        var oldGuest=start();
        var oldCode=challenge(oldGuest,"52");
        var id=id(user);
        var path=ACCOUNTS+"/"+id;
        var change=path+"/status-changes";
        var data=call(staff,"GET",path,null,null);
        try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var first=pool.submit(()->call(staff,"POST",change,STOP,tag(data)).statusCode());
            var other=pool.submit(()->call(staff,"POST",change,STOP,tag(data)).statusCode());
            assertEquals(java.util.Set.of(200,412),java.util.Set.of(first.get(),other.get()));
        }
        assertEquals(401,call(user,"GET","me",null,null).statusCode());
        assertEquals(401,call(second,"GET","me",null,null).statusCode());
        var suspended=call(staff,"GET",path,null,null);
        assertTrue(call(staff,"GET",ACCOUNTS+"?status=SUSPENDED&accountId="+id,null,null).body().contains(id));
        assertEquals(200,call(staff,"POST",change,RESTORE,tag(suspended)).statusCode());
        assertEquals(401,call(second,"GET","me",null,null).statusCode());
        assertEquals(422,verify(oldGuest,oldCode).statusCode());
        var history=call(staff,"GET",HISTORY+"?subjectId="+id,null,null);
        var events=json.readTree(history.body()).get("items");
        assertEquals(2,events.size());
        assertEquals("ACCOUNT_RESTORED",events.get(0).get("action").asString());
        assertEquals("FRAUD",events.get(1).get("reasonCode").asString());
        var ref=events.get(0).get("requestId").asString();
        var one=call(staff,"GET",HISTORY+"?requestId="+ref,null,null);
        assertEquals(1,json.readTree(one.body()).get("items").size());
    }

    @Test
    void newSignInsBlockedOnlyWhileSuspended() throws Exception {
        var staff=login("98");
        var user=login("53");
        var id=id(user);
        var path=ACCOUNTS+"/"+id;
        var current=call(staff,"GET",path,null,null);
        var stopped=call(staff,"POST",path+"/status-changes",STOP,tag(current));
        var blocked=start();
        assertEquals(422,verify(blocked,challenge(blocked,"53")).statusCode());
        assertEquals(200,call(staff,"POST",path+"/status-changes",RESTORE,tag(stopped)).statusCode());
        assertEquals(id,id(login("53")));
    }
}
