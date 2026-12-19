package in.eb.businesses;

import in.eb.ApiProblem;
import in.eb.Pages.Window;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class BusinessRepository {
    private final JdbcTemplate db;
    BusinessRepository(JdbcTemplate db) { this.db = db; }

    private static final String SELECT = """
        SELECT b.*, (SELECT id FROM verification_case WHERE business_id=b.id AND status='PENDING') pending
        FROM business b
        """;
    private static final RowMapper<Business> MAP = (r, n) -> new Business(r.getObject("id", UUID.class),
            new BusinessProfile(r.getString("name"), r.getString("sector"),
                    r.getObject("locality_id", UUID.class), r.getString("description")),
            r.getString("status"), r.getBoolean("sample"), r.getTimestamp("created_at").toInstant(),
            r.getLong("version"), r.getObject("pending", UUID.class),r.getString("suspension_reason"));

    List<Business> list(UUID actor, Window w) {
        return db.query(SELECT + """
            JOIN business_owner o ON o.business_id=b.id
            WHERE o.account_id=? AND o.ended_at IS NULL
            AND (?::timestamp with time zone IS NULL OR (b.created_at,b.id)<(?,?))
            ORDER BY b.created_at DESC,b.id DESC LIMIT ?
            """, MAP, actor, w.time(), w.time(), w.id(), w.size());
    }

    Business owned(UUID id, UUID actor, boolean lock) {
        if (lock) {
            // Read the pending ID in a fresh statement after any competing transaction commits.
            if (db.query("""
                    SELECT b.id FROM business b JOIN business_owner o ON o.business_id=b.id
                    WHERE b.id=? AND o.account_id=? AND o.ended_at IS NULL FOR UPDATE OF b,o
                    """, (rs,n) -> 1, id, actor).isEmpty()) throw new ApiProblem(404, "UNAVAILABLE");
        }
        return db.query(SELECT + """
                JOIN business_owner o ON o.business_id=b.id
                WHERE b.id=? AND o.account_id=? AND o.ended_at IS NULL
                """, MAP, id, actor).stream().findFirst().orElseThrow(() -> new ApiProblem(404, "UNAVAILABLE"));
    }

    void checkLocality(UUID locality) {
        if (db.query("SELECT 1 FROM locality WHERE id=? AND enabled FOR SHARE", (rs,n) -> 1, locality).isEmpty())
            throw ApiProblem.invalid("localityId");
    }

    void insert(UUID id, BusinessProfile profile, UUID actor, boolean sample) {
        db.update("""
            INSERT INTO business(id,name,sector,locality_id,description,sample) VALUES (?,?,?,?,?,?)
            """, id, profile.name(), profile.category(), profile.localityId(), profile.description(), sample);
        db.update("INSERT INTO business_owner(business_id,account_id) VALUES (?,?)", id, actor);
        db.update("INSERT INTO account_role VALUES (?,'OWNER') ON CONFLICT DO NOTHING", actor);
    }

    void edit(UUID id, BusinessProfile profile) {
        db.update("""
            UPDATE business SET name=?,sector=?,locality_id=?,description=?,status='PENDING',
                version=version+1,updated_at=now() WHERE id=?
            """, profile.name(), profile.category(), profile.localityId(), profile.description(), id);
    }

    void standing(UUID id, String status) {
        db.update("UPDATE business SET status=?, version=version+1, updated_at=now() WHERE id=?", status, id);
    }

    void lock(UUID id) {
        db.queryForObject("SELECT id FROM business WHERE id=? FOR UPDATE", UUID.class, id);
    }

    boolean canDecide(UUID id, UUID actor) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT status='PENDING' AND NOT EXISTS (
                SELECT 1 FROM business_owner WHERE business_id=? AND account_id=?
            ) FROM business WHERE id=?
            """, Boolean.class, id, actor, id));
    }

    Business independent(UUID id, UUID actor) {
        return db.query(SELECT + """
            WHERE b.id=? AND NOT EXISTS (SELECT 1 FROM business_owner WHERE business_id=b.id AND account_id=?)
            """,MAP,id,actor).stream().findFirst().orElseThrow(()->new ApiProblem(404,"UNAVAILABLE"));
    }

    void suspend(UUID id, String reason) {
        db.update("""
            UPDATE business SET status='SUSPENDED', suspension_reason=?, version=version+1, updated_at=clock_timestamp()
            WHERE id=?
            """,reason,id);
    }
}
