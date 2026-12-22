package in.eb.identity;

import static org.junit.jupiter.api.Assertions.*;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ApplicationTest extends AccountHttpTest {
    static final String ROOT = "opportunities/30000000-0000-4000-8000-00000000000";
    static final String JOB = ROOT + "1/applications";
    static final String PARTNER = ROOT + "2/applications";
    String tag(HttpResponse<String> r) { return r.headers().firstValue("ETag").orElseThrow(); }
    String id(HttpResponse<String> r) { return json.readTree(r.body()).get("id").asString(); }

    @Test
    void applyOnceWithReviewedFieldsAndNoUnrelatedAccess() throws Exception {
        var user = login("40");
        var owner = login("97");
        var outsider = login("98");
        assertEquals(401,call(start(),"POST",JOB,Map.of(),null).statusCode());
        assertEquals(403,call(owner,"POST",JOB,Map.of(),null).statusCode());
        assertEquals(400,call(user,"POST",JOB,Map.of("consent",true),null).statusCode());
        String preview = ROOT+"1/application-preview";
        var before = call(user,"GET",preview,null,null);
        var profile = call(user,"GET","me",null,null);
        var fields = Map.of("displayName","Sample baker","skills",List.of("Baking","0123456789"),
                "experience","private","investmentBudgetPaise",500000);
        assertEquals(200,call(user,"PATCH","me",fields,tag(profile)).statusCode());
        assertEquals(412,call(user,"POST",JOB,Map.of(),tag(before)).statusCode());
        var reviewed = call(user,"GET",preview,null,null);
        assertFalse(reviewed.body().contains("0123456789"));
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var one = pool.submit(() -> call(user,"POST",JOB,Map.of(),tag(reviewed)));
            var two = pool.submit(() -> call(user,"POST",JOB,Map.of(),tag(reviewed)));
            var success = one.get().statusCode()==201 ? one.get() : two.get();
            var duplicate = one.get().statusCode()==409 ? one.get() : two.get();
            assertEquals(201,success.statusCode(),success.body());
            assertEquals(409,duplicate.statusCode());
            assertEquals(id(success),json.readTree(duplicate.body()).get("existingId").asString());
            var path = "applications/"+id(success);
            assertEquals(404,call(outsider,"GET",path,null,null).statusCode());
            assertEquals(404,call(outsider,"GET",JOB,null,null).statusCode());
            assertEquals(404,call(outsider,"POST",path+"/status-changes",Map.of("to","REJECTED"),tag(success)).statusCode());
            var queue = call(owner,"GET",JOB+"?status=SUBMITTED",null,null);
            assertEquals(200,queue.statusCode(),queue.body());
            assertTrue(queue.body().contains("Baking"));
            assertFalse(queue.body().matches(".*(0123456789|private|investmentBudget|phone|seekerId|evidence).*"));
            assertEquals(1,json.readTree(queue.body()).get("items").size());
            assertTrue(call(user,"GET","me/applications",null,null).body().contains(id(success)));
            assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM notification WHERE application_id=?::uuid",
                    Integer.class,id(success)));
        }
    }

    @Test
    void concurrentDecisionAndWithdrawalHaveOneWinnerAndOneAlert() throws Exception {
        var owner = login("97");
        var user = login("41");
        var applied = call(user,"POST",PARTNER,Map.of(),null);
        assertEquals(201,applied.statusCode(),applied.body());
        var path = "applications/"+id(applied);
        var change = path+"/status-changes";
        var shortlist = Map.of("to","SHORTLISTED");
        var withdraw = Map.of("to","WITHDRAWN");
        assertEquals(428,call(owner,"POST",change,shortlist,null).statusCode());
        assertEquals(409,call(user,"POST",change,shortlist,tag(applied)).statusCode());
        assertEquals(409,call(owner,"POST",change,Map.of("to","ACCEPTED"),tag(applied)).statusCode());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> call(owner,"POST",change,shortlist,tag(applied)).statusCode());
            var b = pool.submit(() -> call(user,"POST",change,withdraw,tag(applied)).statusCode());
            assertEquals(Set.of(200,412),Set.of(a.get(),b.get()));
        }
        var current = call(user,"GET",path,null,null);
        assertEquals(2,json.readTree(current.body()).get("history").size());
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE subject_id=?::uuid",Integer.class,id(applied)));
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM notification WHERE application_id=?::uuid",Integer.class,id(applied)));
        if (current.body().contains("SHORTLISTED")) {
            var notices = json.readTree(call(user,"GET","me/notifications",null,null).body());
            var read = "me/notifications/"+notices.at("/items/0/id").asString()+"/read";
            assertEquals(404,call(owner,"PUT",read,null,null).statusCode());
            var first = call(user,"PUT",read,null,null);
            assertEquals(200,first.statusCode());
            assertEquals(first.body(),call(user,"PUT",read,null,null).body());
            current = call(user,"POST",change,withdraw,tag(current));
        }
        assertTrue(current.body().contains("WITHDRAWN"));
        assertEquals(409,call(owner,"POST",change,shortlist,tag(current)).statusCode());
        assertEquals(409,call(user,"POST",PARTNER,Map.of(),null).statusCode());
    }

    @Test
    void closureAndSubmissionSerializeAndReceiptsSurviveClosure() throws Exception {
        var owner = login("97");
        var user = login("42");
        var listing = ROOT+"3";
        var path = listing+"/applications";
        var existing = call(user,"POST",path,Map.of(),null);
        var other = login("43");
        var detail = call(owner,"GET",listing+"/management",null,null);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = pool.submit(() -> call(owner,"POST",listing+"/close",Map.of("reason","Filled"),tag(detail)));
            var b = pool.submit(() -> call(other,"POST",path,Map.of(),null));
            assertEquals(200,a.get().statusCode(),a.get().body());
            assertTrue(Set.of(201,409).contains(b.get().statusCode()));
            assertEquals(b.get().statusCode()==201 ? 2 : 1,json.readTree(call(owner,"GET",path,null,null).body()).get("items").size());
        }
        var late = call(login("44"),"POST",path,Map.of(),null);
        assertEquals(409,late.statusCode());
        assertTrue(late.body().contains("OPPORTUNITY_UNAVAILABLE"));
        assertTrue(call(user,"GET","applications/"+id(existing),null,null).body().contains("Crust & Co."));
        assertEquals(404,call(null,"GET",listing,null,null).statusCode());
    }

    @Test
    void submissionWaitingOnALockedListingRechecksItsDeadline(
            @org.springframework.beans.factory.annotation.Autowired org.springframework.transaction.support.TransactionTemplate tx)
            throws Exception {
        var user = login("45");
        var listing = ROOT + "5";
        var id = UUID.fromString(listing.substring("opportunities/".length()));
        assertEquals(200,call(null,"GET",listing,null,null).statusCode());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var result = tx.execute(transaction -> {
                jdbc.queryForObject("SELECT id FROM opportunity WHERE id=? FOR UPDATE",UUID.class,id);
                var submitting = pool.submit(() -> call(user,"POST",listing+"/applications",Map.of(),null));
                // Wait for the real HTTP transaction to queue behind our row lock.
                long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
                while (!jdbc.queryForObject("""
                        SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted
                            AND pg_backend_pid() = ANY(pg_blocking_pids(pid)))
                        """,Boolean.class)) {
                    assertFalse(submitting.isDone(),"Submission did not wait for the listing lock");
                    assertTrue(System.nanoTime()<deadline,"No application transaction queued");
                    java.util.concurrent.locks.LockSupport.parkNanos(10_000_000);
                }
                jdbc.update("UPDATE opportunity SET expires_at=statement_timestamp() WHERE id=?",id);
                return submitting;
            });
            var response = result.get();
            assertEquals(409,response.statusCode(),response.body());
            assertEquals("OPPORTUNITY_UNAVAILABLE",json.readTree(response.body()).get("code").asString());
        }
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM application WHERE opportunity_id=?",Integer.class,id));
    }

    @Test
    void failedAuditRollsBackTheReceiptHistoryAndAlertBeforeRetry() throws Exception {
        var applicant = login("46");
        var path = ROOT+"6/applications";
        // Reject the last write in the disposable schema, after the notification has been queued.
        jdbc.execute("""
            ALTER TABLE audit_event ADD CONSTRAINT block_test_submission
            CHECK (action <> 'APPLICATION_SUBMITTED') NOT VALID
            """);
        try {
            var failed = call(applicant,"POST",path,Map.of(),null);
            assertEquals(500,failed.statusCode(),failed.body());
            assertFalse(failed.body().contains("block_test_submission"));
        } finally {
            jdbc.execute("ALTER TABLE audit_event DROP CONSTRAINT block_test_submission");
        }
        assertEquals(0,json.readTree(call(applicant,"GET","me/applications",null,null).body()).get("items").size());
        var retried = call(applicant,"POST",path,Map.of(),null);
        assertEquals(201,retried.statusCode(),retried.body());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM application_status_event WHERE application_id=?::uuid",
                Integer.class,id(retried)));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM notification WHERE application_id=?::uuid",
                Integer.class,id(retried)));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE subject_id=?::uuid",
                Integer.class,id(retried)));
    }
}
