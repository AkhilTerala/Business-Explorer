package in.eb.discovery;

import in.eb.Pages.Window;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class SavedRepository {
    record Reference(UUID opportunityId, Instant savedAt) {}
    private final JdbcTemplate db;

    SavedRepository(JdbcTemplate db) { this.db = db; }

    boolean save(UUID actor, UUID id) {
        // Check visibility and save in the same statement. A duplicate retains its original position.
        return Boolean.TRUE.equals(db.queryForObject("""
            WITH visible AS (SELECT id FROM public_listing WHERE id=?),
            inserted AS (
                INSERT INTO saved_opportunity(account_id,opportunity_id)
                SELECT ?,id FROM visible ON CONFLICT DO NOTHING
            )
            SELECT EXISTS (SELECT 1 FROM visible)
            """, Boolean.class, id, actor));
    }

    void remove(UUID actor, UUID id) {
        db.update("DELETE FROM saved_opportunity WHERE account_id=? AND opportunity_id=?", actor, id);
    }

    List<Reference> list(UUID actor, UUID listing, Window w) {
        return db.query("""
            SELECT opportunity_id,saved_at FROM saved_opportunity
            WHERE account_id=? AND (?::uuid IS NULL OR opportunity_id=?)
              AND (?::timestamptz IS NULL OR (saved_at,opportunity_id)<(?,?))
            ORDER BY saved_at DESC,opportunity_id DESC LIMIT ?
            """, (r,n) -> new Reference(r.getObject(1,UUID.class), r.getTimestamp(2).toInstant()),
            actor, listing, listing, w.time(), w.time(), w.id(), w.size());
    }
}
