package in.eb.applications;

import in.eb.ApiProblem;
import in.eb.ListingTypes.Type;
import in.eb.Pages.Window;
import static in.eb.applications.Application.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

@Repository
class ApplicationRepository {
    record Participant(Application item, UUID seeker, boolean applicant, boolean verified) {}
    private final JdbcTemplate db;

    ApplicationRepository(JdbcTemplate db) { this.db = db; }

    private static final String FROM = """
        FROM application a JOIN opportunity o ON o.id=a.opportunity_id
        JOIN business b ON b.id=o.business_id JOIN listing_review r ON r.id=a.approved_review_id
        """;
    private static final String SUMMARY = """
        SELECT a.*,o.business_id,r.public_terms->>'title' title,r.public_terms->>'business_name' business_name,
               r.public_terms->>'type' type,b.status='VERIFIED' verified
        """ + FROM;
    private static final String OWNER = """
        EXISTS (SELECT 1 FROM business_owner m WHERE m.business_id=o.business_id AND m.account_id=? AND m.ended_at IS NULL)
        """;

    private static Application summary(ResultSet r, int n) throws SQLException {
        return new Application(r.getObject("id",UUID.class),r.getObject("opportunity_id",UUID.class),
                r.getObject("business_id",UUID.class),r.getString("business_name"),Type.valueOf(r.getString("type")),
                r.getString("title"),new Candidate(r.getString("display_name"),
                Arrays.asList((String[])r.getArray("skills").getArray())),
                r.getTimestamp("submitted_at").toInstant(),Status.valueOf(r.getString("status")),r.getLong("version"));
    }

    // Serialize changes with business review, closure, expiry and other participants.
    void lockListing(UUID listing) {
        if (db.query("""
            SELECT b.id FROM business b JOIN opportunity o ON o.business_id=b.id WHERE o.id=? FOR UPDATE OF b
            """, (r,n) -> 1,listing).isEmpty()) throw unavailable();
        db.queryForObject("SELECT id FROM opportunity WHERE id=? FOR UPDATE",UUID.class,listing);
    }

    private ApiProblem unavailable() { return new ApiProblem(409,"OPPORTUNITY_UNAVAILABLE"); }

    boolean owns(UUID actor, UUID listing) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM opportunity o WHERE o.id=? AND "
                + OWNER + ")",Boolean.class,listing,actor));
    }

    UUID existing(UUID actor, UUID listing) {
        return db.query("SELECT id FROM application WHERE seeker_id=? AND opportunity_id=?",
                (r,n) -> r.getObject(1,UUID.class),actor,listing).stream().findFirst().orElse(null);
    }

    UUID insert(UUID actor, UUID listing, Candidate snapshot) {
        // A fresh statement after locking rechecks expiry even when the scheduler is late.
        return db.query("""
            INSERT INTO application(opportunity_id,seeker_id,approved_review_id,display_name,skills)
            SELECT p.id,?,r.id,?,? FROM public_listing p JOIN listing_review r ON r.opportunity_id=p.id
            WHERE p.id=? AND r.decision='PUBLISH' RETURNING id
            """, (r,n) -> r.getObject(1,UUID.class),actor,snapshot.displayName(),snapshot.skills().toArray(String[]::new),
                listing).stream().findFirst().orElseThrow(this::unavailable);
    }

    private static final String FILTER = """
            AND (?::text IS NULL OR a.status=?)
            AND (?::timestamptz IS NULL OR (a.submitted_at,a.id)<(?,?))
            ORDER BY a.submitted_at DESC,a.id DESC LIMIT ?
            """;

    private static String matching(boolean owner) {
        String fields = owner ? "a.display_name,array_to_string(a.skills,' ')"
                : "r.public_terms->>'title',r.public_terms->>'business_name'";
        return " AND (?::text IS NULL OR r.public_terms->>'type'=?) AND concat_ws(' '," + fields + ") ILIKE ? ESCAPE '!' ";
    }

    private static String pattern(String query) {
        return "%" + query.replace("!","!!").replace("%","!%").replace("_","!_") + "%";
    }

    List<Application> list(UUID actor, UUID listing, Status status, Type type, String query, Window w) {
        String filter = status == null ? null : status.name();
        String kind = type == null ? null : type.name();
        if (listing == null) return db.query(SUMMARY + " WHERE a.seeker_id=? " + matching(false) + FILTER,
                ApplicationRepository::summary,actor,kind,kind,pattern(query),filter,filter,w.time(),w.time(),w.id(),w.size());
        return db.query(SUMMARY + " WHERE o.id=? AND " + OWNER + matching(true) + FILTER, ApplicationRepository::summary,
                listing,actor,kind,kind,pattern(query),filter,filter,w.time(),w.time(),w.id(),w.size());
    }

    Map<Status, Long> counts(UUID actor, UUID listing, Type type, String query) {
        var counts = new EnumMap<Status, Long>(Status.class);
        for (var status : Status.values()) counts.put(status,0L);
        String kind = type == null ? null : type.name();
        RowCallbackHandler read = row -> counts.put(Status.valueOf(row.getString("status")),row.getLong("total"));
        String select = "SELECT a.status,count(*) AS total " + FROM;
        if (listing == null) db.query(select + " WHERE a.seeker_id=? " + matching(false) + " GROUP BY a.status",
                read,actor,kind,kind,pattern(query));
        else db.query(select + " WHERE o.id=? AND " + OWNER + matching(true) + " GROUP BY a.status",
                read,listing,actor,kind,kind,pattern(query));
        return counts;
    }

    Participant find(UUID actor, UUID id) {
        return db.query(SUMMARY + " WHERE a.id=? AND (a.seeker_id=? OR " + OWNER + ")", (r,n) -> {
            var seeker = r.getObject("seeker_id",UUID.class);
            return new Participant(summary(r,n),seeker,actor.equals(seeker),r.getBoolean("verified"));
        },id,actor,actor).stream().findFirst().orElseThrow(() -> new ApiProblem(404,"UNAVAILABLE"));
    }

    Participant lock(UUID actor, UUID id) {
        var before = find(actor,id);
        lockListing(before.item().opportunityId());
        db.queryForObject("SELECT id FROM application WHERE id=? FOR UPDATE",UUID.class,id);
        if (!before.applicant()) {
            if (db.query("""
                SELECT account_id FROM business_owner WHERE business_id=? AND account_id=? AND ended_at IS NULL FOR SHARE
                """,(r,n) -> 1,before.item().businessId(),actor).isEmpty()) throw new ApiProblem(404,"UNAVAILABLE");
        }
        return find(actor,id);
    }

    void move(UUID id, Status next, boolean applicant) {
        db.update("""
            UPDATE application SET status=?,version=version+1,
                first_owner_response_at=CASE WHEN ? THEN first_owner_response_at
                    ELSE coalesce(first_owner_response_at,clock_timestamp()) END WHERE id=?
            """, next.name(),applicant,id);
    }

    void append(UUID actor, UUID id, Status old) {
        db.update("""
            INSERT INTO application_status_event(application_id,sequence,actor_id,old_status,new_status)
            SELECT id,version,?,?,status FROM application WHERE id=?
            """,actor,old == null ? null : old.name(),id);
        db.update("""
            INSERT INTO notification(recipient_id,application_id,sequence)
            SELECT CASE WHEN a.seeker_id=? THEN m.account_id ELSE a.seeker_id END,a.id,a.version
            FROM application a JOIN opportunity o ON o.id=a.opportunity_id
            JOIN business_owner m ON m.business_id=o.business_id AND m.ended_at IS NULL
            WHERE a.id=? ON CONFLICT DO NOTHING
            """,actor,id);
    }

    List<Event> history(Application item) {
        return db.query("""
            SELECT new_status,recorded_at FROM application_status_event
            WHERE application_id=? AND sequence<=? ORDER BY sequence
            """,(r,n) -> new Event(Status.valueOf(r.getString(1)),r.getTimestamp(2).toInstant()),item.id(),item.version());
    }
}
