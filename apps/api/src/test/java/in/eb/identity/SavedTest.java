package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class SavedTest extends AccountHttpTest {
    static final String SAVED = "me/saved-opportunities";
    static final String JOB = "30000000-0000-4000-8000-000000000001";
    static final String OTHER = "30000000-0000-4000-8000-000000000002";

    @Test
    void savesAreUniquePrivateAndSurviveSignInAndLossOfVisibility() throws Exception {
        var user = login("12");
        var stranger = login("13");
        String path = SAVED + "/" + JOB;
        assertEquals(401, call(start(),"GET",SAVED,null,null).statusCode());
        assertEquals(403, call(new Browser(user.cookie(),"wrong"),"PUT",path,null,null).statusCode());
        assertEquals(404, call(user,"PUT",SAVED + "/" + UUID.randomUUID(),null,null).statusCode());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = pool.submit(() -> call(user,"PUT",path,null,null).statusCode());
            var second = pool.submit(() -> call(user,"PUT",path,null,null).statusCode());
            assertEquals(204, first.get());
            assertEquals(204, second.get());
        }
        assertEquals(204, call(user,"PUT",SAVED + "/" + OTHER,null,null).statusCode());
        assertEquals(204, call(stranger,"DELETE",path,null,null).statusCode());
        assertFalse(call(stranger,"GET",SAVED,null,null).body().contains(JOB));
        var page = json.readTree(call(login("12"),"GET",SAVED+"?limit=1",null,null).body());
        assertEquals(OTHER, page.at("/items/0/listing/id").asString());
        String next = SAVED + "?cursor=" + page.get("nextCursor").asString();
        assertEquals(400, call(stranger,"GET",next,null,null).statusCode());
        assertEquals(400, call(user,"GET",next+"&opportunityId="+JOB,null,null).statusCode());
        assertTrue(call(user,"GET",next,null,null).body().contains("Café Shift Supervisor"));
        jdbc.update("UPDATE business SET status='SUSPENDED' WHERE id=(SELECT business_id FROM opportunity WHERE id=?::uuid)", JOB);
        assertEquals(404, call(user,"PUT",path,null,null).statusCode());
        var hidden = json.readTree(call(user,"GET",SAVED+"?opportunityId="+JOB,null,null).body()).get("items");
        assertEquals(1,hidden.size());
        assertTrue(hidden.get(0).get("listing").isNull());
        assertEquals(204, call(user,"DELETE",path,null,null).statusCode());
        assertEquals(204, call(user,"DELETE",path,null,null).statusCode());
        assertFalse(call(user,"GET",SAVED,null,null).body().contains(JOB));
    }
}
