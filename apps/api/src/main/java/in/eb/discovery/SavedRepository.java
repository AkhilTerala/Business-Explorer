package in.eb.discovery;

import in.eb.Pages.Window;
import in.eb.ListingTypes.Type;
import in.eb.discovery.SavedService.Availability;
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

    private static final String MATCHES = """
            FROM saved_opportunity s LEFT JOIN public_listing p ON p.id=s.opportunity_id
            WHERE s.account_id=? AND (?::uuid IS NULL OR s.opportunity_id=?)
              AND (?::boolean IS NULL OR (p.id IS NOT NULL)=?)
              AND (?::text IS NULL OR p.type=?)
            """;

    private Boolean visible(Availability availability) {
        return availability == Availability.ALL ? null : availability == Availability.AVAILABLE;
    }

    List<Reference> list(UUID actor, UUID listing, Availability availability, Type type, Window w) {
        var kind = type == null ? null : type.name();
        var visible = visible(availability);
        return db.query("SELECT s.opportunity_id,s.saved_at " + MATCHES + """
              AND (?::timestamptz IS NULL OR (s.saved_at,s.opportunity_id)<(?,?))
            ORDER BY s.saved_at DESC,s.opportunity_id DESC LIMIT ?
            """, (r,n) -> new Reference(r.getObject(1,UUID.class), r.getTimestamp(2).toInstant()),
            actor, listing, listing, visible, visible, kind, kind, w.time(), w.time(), w.id(), w.size());
    }

    long count(UUID actor, UUID listing, Availability availability, Type type) {
        var kind = type == null ? null : type.name();
        var visible = visible(availability);
        return db.queryForObject("SELECT count(*) " + MATCHES, Long.class,
                actor, listing, listing, visible, visible, kind, kind);
    }
}
