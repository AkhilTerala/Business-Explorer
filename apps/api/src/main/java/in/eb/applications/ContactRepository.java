package in.eb.applications;

import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ContactRepository {
    record State(boolean granted, long version, String notice, Instant changedAt, String business, long businessVersion) {
        String tag(UUID id) {
            return "\"" + id + "-consent-" + version + "-" + businessVersion + "\"";
        }
    }
    private final JdbcTemplate db;
    ContactRepository(JdbcTemplate db) { this.db = db; }

    State latest(Application item) {
        return db.queryForObject("""
            SELECT b.name,b.version,e.sequence,e.action,e.notice_version,e.recorded_at
            FROM business b LEFT JOIN LATERAL (
                SELECT * FROM contact_consent_event WHERE application_id=? ORDER BY sequence DESC LIMIT 1
            ) e ON true WHERE b.id=?
            """,(r,n) -> new State("GRANTED".equals(r.getString(4)),r.getLong(3),r.getString(5),
                r.getTimestamp(6) == null ? null : r.getTimestamp(6).toInstant(),r.getString(1),r.getLong(2)),
                item.id(),item.businessId());
    }

    void append(UUID id, UUID actor, long sequence, boolean grant, String notice) {
        db.update("""
            INSERT INTO contact_consent_event(application_id,seeker_id,sequence,action,notice_version)
            VALUES (?,?,?,?,?)
            """,id,actor,sequence,grant ? "GRANTED" : "REVOKED",notice);
    }
}
