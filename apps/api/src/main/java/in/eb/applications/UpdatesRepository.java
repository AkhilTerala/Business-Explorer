package in.eb.applications;

import in.eb.ApiProblem;
import in.eb.Pages.Window;
import in.eb.applications.Application.Status;
import in.eb.applications.Application.Update;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class UpdatesRepository {
    private final JdbcTemplate db;
    UpdatesRepository(JdbcTemplate db) { this.db = db; }

    private static final String ACCESS = """
        FROM notification n JOIN application_status_event e USING(application_id,sequence)
        JOIN application a ON a.id=n.application_id JOIN listing_review r ON r.id=a.approved_review_id
        WHERE n.recipient_id=? AND (a.seeker_id=n.recipient_id OR EXISTS (
            SELECT 1 FROM business_owner m WHERE m.business_id=r.business_id
                AND m.account_id=n.recipient_id AND m.ended_at IS NULL))
        """;
    private static final String FEED = "SELECT n.id,n.application_id,r.public_terms->>'title' title,e.new_status,n.created_at,n.read_at " + ACCESS;

    private static final RowMapper<Update> MAP = (r,n) -> new Update(r.getObject(1,UUID.class),
            r.getObject(2,UUID.class),r.getString(3),Status.valueOf(r.getString(4)),r.getTimestamp(5).toInstant(),
            r.getTimestamp(6) == null ? null : r.getTimestamp(6).toInstant());

    List<Update> list(UUID actor, Window w, boolean unread) {
        return db.query(FEED + (unread ? " AND n.read_at IS NULL " : " ") + """
            AND (?::timestamptz IS NULL OR (n.created_at,n.id)<(?,?))
            ORDER BY n.created_at DESC,n.id DESC LIMIT ?
            """, MAP,actor,w.time(),w.time(),w.id(),w.size());
    }

    long unread(UUID actor) {
        return db.queryForObject("SELECT count(*) " + ACCESS + " AND n.read_at IS NULL", Long.class, actor);
    }

    void readAll(UUID actor) {
        db.update("UPDATE notification SET read_at=clock_timestamp() WHERE id IN (SELECT n.id " + ACCESS
                + " AND n.read_at IS NULL)", actor);
    }

    Update read(UUID actor, UUID id) {
        db.update("UPDATE notification SET read_at=clock_timestamp() WHERE id=? AND recipient_id=? AND read_at IS NULL",
                id,actor);
        return db.query(FEED + " AND n.id=?",MAP,actor,id).stream().findFirst()
                .orElseThrow(() -> new ApiProblem(404,"UNAVAILABLE"));
    }
}
