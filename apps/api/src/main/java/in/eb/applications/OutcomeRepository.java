package in.eb.applications;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import in.eb.applications.ApplicationRepository.Participant;

@Repository
class OutcomeRepository {
    private final JdbcTemplate db;
    OutcomeRepository(JdbcTemplate db) { this.db = db; }

    private String party(Participant p) { return p.applicant() ? "SEEKER" : "OWNER"; }

    boolean record(Participant p, UUID actor) {
        return db.update("""
            INSERT INTO outcome_attestation(application_id,party,actor_id)
            VALUES (?,?,?) ON CONFLICT (application_id,party) DO NOTHING
            """,p.item().id(),party(p),actor) == 1;
    }

    Application.Outcome state(Participant p) {
        if (p.item().status() != Application.Status.ACCEPTED) return null;
        return db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM outcome_attestation WHERE application_id=? AND party=?),
                   (SELECT confirmed_at FROM confirmed_outcome WHERE application_id=?)
            """,(r,n) -> {
            var confirmedAt = r.getTimestamp(2);
            return new Application.Outcome(r.getBoolean(1),confirmedAt != null,
                    confirmedAt == null ? null : confirmedAt.toInstant());
        },p.item().id(),party(p),p.item().id());
    }
}
