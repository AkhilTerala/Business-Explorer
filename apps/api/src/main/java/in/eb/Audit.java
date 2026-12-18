package in.eb;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class Audit {
    private final JdbcTemplate db;
    Audit(JdbcTemplate db) { this.db = db; }

    public void record(UUID actor, String action, String type, UUID subject, String before, String after) {
        db.update("""
            INSERT INTO audit_event(actor_id,action,subject_type,subject_id,from_status,to_status)
            VALUES (?,?,?,?,?,?)
            """, actor, action, type, subject, before, after);
    }
}
