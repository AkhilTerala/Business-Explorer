package in.eb.verification;

import in.eb.ApiProblem;
import in.eb.Pages.Window;
import in.eb.businesses.Business;
import in.eb.businesses.BusinessProfile;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class VerificationRepository {
    private final JdbcTemplate db;
    VerificationRepository(JdbcTemplate db) { this.db = db; }

    private static final RowMapper<Review> MAP = (rs,n) -> {
        Timestamp decided = rs.getTimestamp("decided_at");
        return new Review(rs.getObject("id", UUID.class), rs.getObject("business_id", UUID.class),
                new BusinessProfile(rs.getString("name"), rs.getString("sector"),
                        rs.getObject("locality_id", UUID.class), rs.getString("description")),
                rs.getTimestamp("submitted_at").toInstant(), Review.Status.valueOf(rs.getString("status")),
                decided == null ? null : decided.toInstant(), rs.getString("decision_reason"), rs.getLong("version"));
    };

    private static final String INDEPENDENT = """
        AND NOT EXISTS (SELECT 1 FROM business_owner o WHERE o.business_id=c.business_id AND o.account_id=?)
        """;
    private static final String PAGE = """
        AND (?::timestamptz IS NULL OR (c.submitted_at,c.id)<(?,?))
        ORDER BY c.submitted_at DESC, c.id DESC LIMIT ?
        """;

    List<Review> history(UUID business, Window w) {
        return db.query("SELECT c.* FROM verification_case c WHERE c.business_id=? " + PAGE,
                MAP, business, w.time(), w.time(), w.id(), w.size());
    }

    List<Review> queue(UUID reviewer, Review.Status status, Window w) {
        return db.query("SELECT c.* FROM verification_case c WHERE c.status=? " + INDEPENDENT + PAGE,
                MAP, status.name(), reviewer, w.time(), w.time(), w.id(), w.size());
    }

    Review.Detail detail(UUID id, UUID actor, boolean lock) {
        return db.query("""
            SELECT c.*,e.file_id FROM verification_case c JOIN case_evidence e ON e.case_id=c.id
            WHERE c.id=?
            """ + INDEPENDENT + (lock ? " FOR UPDATE OF c" : ""),
                (rs,n) -> new Review.Detail(MAP.mapRow(rs, n), rs.getObject("file_id", UUID.class)),
                id, actor).stream().findFirst().orElseThrow(() -> new ApiProblem(404, "UNAVAILABLE"));
    }

    record FileReference(UUID key, byte[] digest) {}

    FileReference evidence(UUID file, UUID reviewer) {
        var franchise = db.query("""
            SELECT f.object_key,f.sha256 FROM private_file f
            JOIN listing_review c ON c.authorization_file_id=f.id
            JOIN opportunity o ON c.opportunity_id=o.id JOIN business b ON b.id=c.business_id
            WHERE f.id=? AND f.status='CLEARED' AND f.kind='SAMPLE_FRANCHISE' AND c.decision IS NULL
                AND o.status='PENDING' AND c.submitted_version=o.version AND b.status='VERIFIED'
            """ + INDEPENDENT + " FOR SHARE OF o,f",
                (r,n) -> new FileReference(r.getObject(1,UUID.class), r.getBytes(2)), file, reviewer);
        if (!franchise.isEmpty()) return franchise.getFirst();
        return db.query("""
            SELECT f.object_key,f.sha256 FROM private_file f JOIN case_evidence e ON e.file_id=f.id
            JOIN verification_case c ON c.id=e.case_id JOIN business b ON b.id=c.business_id
            WHERE f.id=? AND f.status='CLEARED' AND c.status='PENDING' AND b.status='PENDING'
            """ + INDEPENDENT + " FOR SHARE OF c,f",
                (r,n) -> new FileReference(r.getObject(1,UUID.class), r.getBytes(2)), file, reviewer)
                .stream().findFirst().orElseThrow(() -> new ApiProblem(404, "UNAVAILABLE"));
    }

    void register(UUID actor, Business business, UUID file, UUID key, String kind, byte[] digest, int size) {
        db.update("""
            INSERT INTO private_file(id,business_id,business_version,uploaded_by,object_key,kind,
                declared_type,detected_type,size_bytes,sha256,status)
            VALUES (?,?,?,?,?,?,'text/plain','text/plain',?,?,'CLEARED')
            """, file, business.id(), business.version(), actor, key, kind, size, digest);
    }

    Review submit(UUID actor, Business business, UUID file) {
        if (db.query("""
                SELECT id FROM private_file WHERE business_id=? AND business_version=? AND id=?
                AND kind='SAMPLE_REGISTRATION' AND status='CLEARED' AND NOT EXISTS (SELECT 1 FROM case_evidence WHERE file_id=private_file.id)
                FOR UPDATE
                """, (rs,n) -> 1, business.id(), business.version(), file).isEmpty())
            throw ApiProblem.invalid("evidenceIds");
        var p = business.profile();
        var review = db.queryForObject("""
            INSERT INTO verification_case(id,business_id,submitted_by,name,sector,locality_id,description)
            VALUES (?,?,?,?,?,?,?) RETURNING *
            """, MAP, UUID.randomUUID(), business.id(), actor, p.name(), p.category(), p.localityId(), p.description());
        db.update("INSERT INTO case_evidence(business_id,case_id,file_id) VALUES (?,?,?)", business.id(), review.id(), file);
        return review;
    }

    boolean inspected(UUID file, UUID reviewer) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM audit_event WHERE actor_id=? AND subject_type='FILE'
                AND subject_id=? AND action='EVIDENCE_READ')
            """, Boolean.class, reviewer, file));
    }

    Review decide(UUID id, UUID reviewer, Review.Status status, String reason) {
        return db.queryForObject("""
            UPDATE verification_case SET decided_by=?,decided_at=clock_timestamp(),status=?,decision_reason=?,
                version=version+1 WHERE id=? AND status='PENDING' RETURNING *
            """, MAP, reviewer, status.name(), reason, id);
    }
}
