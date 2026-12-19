package in.eb.admin;

import in.eb.ApiProblem;
import in.eb.Pages.Window;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class AccessRepository {
    enum Status { ACTIVE, SUSPENDED }
    enum Reason { FRAUD, HARASSMENT, SPAM, REVIEW_CLEARED }
    record Entry(UUID id, Status status, Instant createdAt, boolean owner, long version) {}
    record Event(UUID requestId, Instant occurredAt, UUID actorId, String action, UUID subjectId, String fromStatus,
                 String toStatus, String reasonCode, UUID id) {}

    private static final String DIRECTORY = """
        SELECT a.id,a.status,a.created_at,a.version,
            EXISTS (SELECT 1 FROM business_owner WHERE account_id=a.id AND ended_at IS NULL) AS owner
        FROM account a WHERE a.id<>? AND NOT EXISTS (
            SELECT 1 FROM account_role WHERE account_id=a.id AND role='ADMIN')
        """;
    private static final RowMapper<Entry> MAP = (r,n) -> new Entry(r.getObject("id",UUID.class),
            Status.valueOf(r.getString("status")),r.getTimestamp("created_at").toInstant(),
            r.getBoolean("owner"),r.getLong("version"));

    private final JdbcTemplate db;
    AccessRepository(JdbcTemplate db) { this.db=db; }

    List<Entry> accounts(UUID actor, Status status, UUID id, Window w) {
        return db.query(DIRECTORY+"""
            AND a.status=? AND (?::uuid IS NULL OR a.id=?)
            AND (?::timestamptz IS NULL OR (a.created_at,a.id)<(?,?))
            ORDER BY a.created_at DESC,a.id DESC LIMIT ?
            """,MAP,actor,status.name(),id,id,w.time(),w.time(),w.id(),w.size());
    }

    Entry read(UUID actor, UUID id, boolean lock) {
        return db.query(DIRECTORY+" AND a.id=? "+(lock?"FOR UPDATE OF a":""),MAP,actor,id)
                .stream().findFirst().orElseThrow(()->new ApiProblem(404,"UNAVAILABLE"));
    }

    void change(UUID actor, Entry account, Status next, Reason reason) {
        db.update("UPDATE account SET status=?,version=version+1,updated_at=statement_timestamp(),access_changed_at=clock_timestamp() WHERE id=?",
                next.name(),account.id());
        if (next==Status.SUSPENDED) {
            db.update("UPDATE web_session SET revoked_at=clock_timestamp() WHERE account_id=? AND revoked_at IS NULL",
                    account.id());
        }
        db.update("""
            INSERT INTO audit_event(actor_id,action,subject_type,subject_id,from_status,to_status,reason_code)
            VALUES (?,?,'ACCOUNT',?,?,?,?)
            """,actor,next==Status.SUSPENDED?"ACCOUNT_SUSPENDED":"ACCOUNT_RESTORED",
                account.id(),account.status().name(),next.name(),reason.name());
    }

    // Allowlist staff decisions only. Never expose the actor of a filing or a contact disclosure.
    List<Event> events(UUID request, UUID subject, Window w) {
        return db.query("""
            SELECT id,request_id,occurred_at,actor_id,action,subject_id,from_status,to_status,reason_code
            FROM audit_event WHERE action IN ('REQUEST_DECIDED','LISTING_REVIEWED','MODERATOR_CLOSED',
                'BUSINESS_SUSPENDED','REPORT_DISMISSED','REPORT_SUBSTANTIATED','ACCOUNT_SUSPENDED','ACCOUNT_RESTORED')
            AND (?::uuid IS NULL OR request_id=?) AND (?::uuid IS NULL OR subject_id=?)
            AND (?::timestamptz IS NULL OR (occurred_at,id)<(?,?))
            ORDER BY occurred_at DESC,id DESC LIMIT ?
            """,(r,n)->new Event(r.getObject("request_id",UUID.class),r.getTimestamp("occurred_at").toInstant(),
                r.getObject("actor_id",UUID.class),r.getString("action"),r.getObject("subject_id",UUID.class),
                r.getString("from_status"),r.getString("to_status"),r.getString("reason_code"),r.getObject("id",UUID.class)),
                request,request,subject,subject,w.time(),w.time(),w.id(),w.size());
    }
}
