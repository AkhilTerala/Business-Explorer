package in.eb.opportunities;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListingExpiry {
    private final JdbcTemplate db;
    ListingExpiry(JdbcTemplate db) { this.db = db; }

    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    @Transactional
    public void expireBatch() {
        // Use the same business-first lock order as interactive writes. Busy rows wait for the next pass.
        db.update("""
            WITH businesses AS MATERIALIZED (
                SELECT b.id FROM business b
                WHERE EXISTS (SELECT 1 FROM opportunity o WHERE o.business_id=b.id
                    AND o.status='PUBLISHED' AND o.expires_at<=statement_timestamp())
                ORDER BY b.id LIMIT 100 FOR UPDATE SKIP LOCKED
            ), due AS MATERIALIZED (
                SELECT o.id FROM opportunity o JOIN businesses b ON b.id=o.business_id
                WHERE o.status='PUBLISHED' AND o.expires_at<=statement_timestamp()
                ORDER BY o.expires_at,o.id LIMIT 100 FOR UPDATE OF o SKIP LOCKED
            ), expired AS (
                UPDATE opportunity o SET status='EXPIRED',version=version+1,updated_at=clock_timestamp()
                FROM due WHERE o.id=due.id AND o.status='PUBLISHED' RETURNING o.id
            )
            INSERT INTO audit_event(action,subject_type,subject_id,from_status,to_status)
            SELECT 'LISTING_EXPIRED','OPPORTUNITY',id,'PUBLISHED','EXPIRED' FROM expired
            """);
    }
}
