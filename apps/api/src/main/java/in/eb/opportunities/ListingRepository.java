package in.eb.opportunities;

import in.eb.ApiProblem;
import in.eb.ListingTypes.*;
import in.eb.Pages.Window;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import static in.eb.opportunities.ManagedListing.*;

@Repository
class ListingRepository {
    private final JdbcTemplate db;
    ListingRepository(JdbcTemplate db) { this.db = db; }

    private static final String STATUS =
            "CASE WHEN o.status='PUBLISHED' AND o.expires_at<=statement_timestamp() THEN 'EXPIRED' ELSE o.status END";

    private static final String SELECT = """
        SELECT o.id,o.business_id,o.type,o.title,o.description,o.content_language,o.locality_id,
            o.expires_at,o.created_at,o.version,b.name,b.status AS standing,o.published_at,o.closed_at,o.closure_reason,
            %s AS status,
            j.employment_kind,j.pay_period,j.work_hours,j.skills,p.role,p.ownership_terms,p.profit_terms,
            f.authorization_summary,f.authorization_file_id,lr.submitted_at,lr.reason,
            coalesce(j.pay_min_paise,p.capital_min_paise,f.investment_min_paise) lo,
            coalesce(j.pay_max_paise,p.capital_max_paise,f.investment_max_paise) hi
        FROM opportunity o JOIN business b ON b.id=o.business_id
        LEFT JOIN job_detail j ON j.opportunity_id=o.id
        LEFT JOIN partnership_detail p ON p.opportunity_id=o.id
        LEFT JOIN franchise_detail f ON f.opportunity_id=o.id
        LEFT JOIN LATERAL (SELECT submitted_at,reason FROM listing_review WHERE opportunity_id=o.id
            ORDER BY submitted_version DESC LIMIT 1) lr ON true
        """.formatted(STATUS);

    private static Details terms(ResultSet r, Type type) throws SQLException {
        Long lo = r.getObject("lo", Long.class);
        var value = lo == null ? null : new Money(lo, r.getLong("hi"));
        return switch (type) {
            case JOB -> new Job(r.getString("employment_kind") == null ? null : Employment.valueOf(r.getString("employment_kind")),
                    value, r.getString("pay_period") == null ? null : Period.valueOf(r.getString("pay_period")),
                    r.getString("work_hours"), r.getArray("skills") == null ? null :
                    Arrays.asList((String[]) r.getArray("skills").getArray()));
            case PARTNERSHIP -> new Partner(r.getString("role"), value, r.getString("ownership_terms"), r.getString("profit_terms"));
            case FRANCHISE -> new Franchise(value, r.getString("authorization_summary"), r.getObject("authorization_file_id", UUID.class));
        };
    }

    private static java.time.Instant instant(ResultSet row, String field) throws SQLException {
        Timestamp time = row.getTimestamp(field);
        return time == null ? null : time.toInstant();
    }

    private static final RowMapper<ManagedListing> MAP = (r,n) -> {
        Type type = Type.valueOf(r.getString("type"));
        return new ManagedListing(r.getObject("id", UUID.class), r.getObject("business_id", UUID.class),
                r.getString("name"), r.getString("standing"), type, r.getString("title"), r.getString("description"),
                r.getObject("locality_id", UUID.class), r.getString("content_language"), r.getTimestamp("expires_at").toInstant(),
                r.getTimestamp("created_at").toInstant(), r.getString("status"), r.getLong("version"), terms(r, type),
                instant(r,"submitted_at"),r.getString("reason"),instant(r,"published_at"),
                instant(r,"closed_at"),r.getString("closure_reason"));
    };

    UUID businessFor(UUID id) {
        return db.query("SELECT business_id FROM opportunity WHERE id=?", (r,n) -> r.getObject(1,UUID.class), id)
                .stream().findFirst().orElseThrow(() -> new ApiProblem(404,"UNAVAILABLE"));
    }

    ManagedListing get(UUID id, boolean lock) {
        return db.query(SELECT + " WHERE o.id=?" + (lock ? " FOR UPDATE OF o" : ""), MAP, id)
                .stream().findFirst().orElseThrow(() -> new ApiProblem(404,"UNAVAILABLE"));
    }

    List<ManagedListing> list(UUID business, OwnerListingPage.Status status, Type type, Window w) {
        var kind = type == null ? null : type.name();
        var state = status == null ? null : status.name();
        return db.query(SELECT + """
            WHERE o.business_id=? AND (?::text IS NULL OR o.type=?)
              AND (?::text IS NULL OR %s=?)
              AND (?::timestamptz IS NULL OR (o.created_at,o.id)<(?,?))
            ORDER BY o.created_at DESC,o.id DESC LIMIT ?
            """.formatted(STATUS), MAP, business, kind, kind, state, state, w.time(), w.time(), w.id(), w.size());
    }

    Map<OwnerListingPage.Status, Long> counts(UUID business, Type type) {
        var counts = new EnumMap<OwnerListingPage.Status, Long>(OwnerListingPage.Status.class);
        for (var status : OwnerListingPage.Status.values()) counts.put(status, 0L);
        var kind = type == null ? null : type.name();
        db.query("SELECT " + STATUS + " AS status,count(*) AS total FROM opportunity o "
                + "WHERE o.business_id=? AND (?::text IS NULL OR o.type=?) GROUP BY 1",
                (org.springframework.jdbc.core.RowCallbackHandler) row ->
                        counts.put(OwnerListingPage.Status.valueOf(row.getString("status")), row.getLong("total")),
                business, kind, kind);
        return counts;
    }

    void insert(UUID id, UUID business, UUID actor, DraftFields.Draft d) {
        db.update("""
            INSERT INTO opportunity(id,business_id,created_by,type,title,description,locality_id,content_language,expires_at)
            VALUES (?,?,?,?,?,?,?,?,?)
            """, id,business,actor,d.type().name(),d.title(),d.description(),d.localityId(),d.contentLanguage(),
                Timestamp.from(d.expiresAt()));
        saveTerms(id,d.details());
    }

    void edit(UUID id, DraftFields.Draft d) {
        db.update("""
            UPDATE opportunity SET title=?,description=?,locality_id=?,content_language=?,expires_at=?,
                version=version+1,updated_at=now() WHERE id=?
            """, d.title(),d.description(),d.localityId(),d.contentLanguage(),Timestamp.from(d.expiresAt()),id);
        saveTerms(id,d.details());
    }

    private Long low(Money amount) { return amount == null ? null : amount.minPaise(); }
    private Long high(Money amount) { return amount == null ? null : amount.maxPaise(); }

    private void saveTerms(UUID id, Details details) {
        switch (details) {
            case Job j -> db.update("""
                INSERT INTO job_detail(opportunity_id,employment_kind,pay_min_paise,pay_max_paise,pay_period,work_hours,skills)
                VALUES (?,?,?,?,?,?,?) ON CONFLICT (opportunity_id) DO UPDATE SET
                employment_kind=excluded.employment_kind,pay_min_paise=excluded.pay_min_paise,pay_max_paise=excluded.pay_max_paise,
                pay_period=excluded.pay_period,work_hours=excluded.work_hours,skills=excluded.skills
                """, id,j.employmentType()==null ? null : j.employmentType().name(), low(j.pay()),high(j.pay()),
                    j.payPeriod()==null ? null : j.payPeriod().name(),j.workHours(),
                    j.skills()==null ? null : j.skills().toArray(String[]::new));
            case Partner p -> db.update("""
                INSERT INTO partnership_detail(opportunity_id,role,capital_min_paise,capital_max_paise,ownership_terms,profit_terms)
                VALUES (?,?,?,?,?,?) ON CONFLICT (opportunity_id) DO UPDATE SET role=excluded.role,
                capital_min_paise=excluded.capital_min_paise,capital_max_paise=excluded.capital_max_paise,
                ownership_terms=excluded.ownership_terms,profit_terms=excluded.profit_terms
                """, id,p.role(),low(p.capital()),high(p.capital()),p.ownershipTerms(),p.profitTerms());
            case Franchise f -> db.update("""
                INSERT INTO franchise_detail(opportunity_id,investment_min_paise,investment_max_paise,authorization_summary,authorization_file_id)
                VALUES (?,?,?,?,?) ON CONFLICT (opportunity_id) DO UPDATE SET investment_min_paise=excluded.investment_min_paise,
                investment_max_paise=excluded.investment_max_paise,authorization_summary=excluded.authorization_summary,
                authorization_file_id=excluded.authorization_file_id
                """, id,low(f.investment()),high(f.investment()),f.authorizationSummary(),f.authorizationEvidenceId());
        }
    }

    private static final String INDEPENDENT = """
        AND NOT EXISTS (SELECT 1 FROM business_owner WHERE business_id=o.business_id AND account_id=?)
        """;

    List<ManagedListing> queue(UUID actor, Window w) {
        return db.query(SELECT + " WHERE o.status='PENDING' " + INDEPENDENT + """
            AND (?::timestamptz IS NULL OR (lr.submitted_at,o.id)<(?,?))
            ORDER BY lr.submitted_at DESC,o.id DESC LIMIT ?
            """, MAP, actor,w.time(),w.time(),w.id(),w.size());
    }

    List<ManagedListing> published(UUID actor, Window w) {
        return db.query(SELECT + " WHERE o.status='PUBLISHED' AND o.expires_at>statement_timestamp() " + INDEPENDENT + """
            AND (?::timestamptz IS NULL OR (o.published_at,o.id)<(?,?))
            ORDER BY o.published_at DESC,o.id DESC LIMIT ?
            """, MAP, actor,w.time(),w.time(),w.id(),w.size());
    }

    void close(UUID id, String reason) {
        if (db.update("""
            UPDATE opportunity SET status='CLOSED',closed_at=statement_timestamp(),closure_reason=?,
                version=version+1,updated_at=clock_timestamp()
            WHERE id=? AND status='PUBLISHED' AND expires_at>statement_timestamp()
            """, reason,id) != 1) throw new ApiProblem(409,"LISTING_LOCKED");
    }

    void independent(UUID id, UUID actor) {
        if (db.query("SELECT o.id FROM opportunity o WHERE o.id=? AND o.status<>'DRAFT' " + INDEPENDENT,
                (r,n) -> 1, id,actor).isEmpty()) throw new ApiProblem(404,"UNAVAILABLE");
    }

    void checkEvidence(UUID business, UUID file) {
        if (file == null) return;
        if (db.query("""
            SELECT f.id FROM private_file f JOIN business b ON b.id=f.business_id
            WHERE f.id=? AND f.business_id=? AND f.kind='SAMPLE_FRANCHISE'
              AND f.status='CLEARED' AND f.business_version=b.version
              AND NOT EXISTS (SELECT 1 FROM listing_review WHERE authorization_file_id=f.id)
            FOR UPDATE OF f
            """, (r,n) -> 1, file,business).isEmpty()) throw ApiProblem.invalid("authorizationEvidenceId");
    }

    void submit(ManagedListing item, UUID actor, UUID file) {
        if (db.update("""
            UPDATE opportunity SET status='PENDING',version=version+1,updated_at=clock_timestamp()
            WHERE id=? AND expires_at>statement_timestamp()
            """,item.id()) != 1) throw new ApiProblem(409,"DEADLINE_PASSED");
        db.update("""
            INSERT INTO listing_review(business_id,opportunity_id,submitted_by,submitted_version,authorization_file_id)
            VALUES (?,?,?,?,?)
            """,item.businessId(),item.id(),actor,item.version()+1,file);
    }

    void decide(ManagedListing item, UUID actor, boolean publish, String reason) {
        if (publish) {
            if (db.update("""
                UPDATE opportunity SET status='PUBLISHED',published_at=statement_timestamp(),updated_at=clock_timestamp(),
                    version=version+1 WHERE id=? AND expires_at>statement_timestamp()
                """,item.id()) != 1) throw new ApiProblem(409, "DEADLINE_PASSED");
            // The deadline can pass after the status update. Never record a decision
            // without a live, allowlisted snapshot. The conflict rolls back both writes.
            int count = db.update("""
                UPDATE listing_review r SET decision='PUBLISH',reason=?,decided_at=clock_timestamp(),
                    reviewer_id=?,public_terms=to_jsonb(p)-'search_document'
                FROM public_listing p
                WHERE p.id=r.opportunity_id AND r.opportunity_id=? AND r.submitted_version=? AND r.decision IS NULL
                """,reason,actor,item.id(),item.version());
            if (count != 1) throw new ApiProblem(409, "DEADLINE_PASSED");
        } else {
            db.update("UPDATE opportunity SET status='DRAFT',updated_at=now(),version=version+1 WHERE id=?",item.id());
            db.update("UPDATE franchise_detail SET authorization_file_id=NULL WHERE opportunity_id=?",item.id());
            int count = db.update("""
                UPDATE listing_review SET decision='RETURN',reason=?,decided_at=clock_timestamp(),reviewer_id=?
                WHERE opportunity_id=? AND submitted_version=? AND decision IS NULL
                """,reason,actor,item.id(),item.version());
            if (count != 1) throw new ApiProblem(409, "LISTING_LOCKED");
        }
    }

    void requireInspection(UUID actor, UUID listing) {
        if (db.query("""
            SELECT 1 FROM listing_review r JOIN private_file f ON f.id=r.authorization_file_id
            JOIN business b ON b.id=f.business_id
            JOIN audit_event a ON a.subject_id=f.id AND a.subject_type='FILE' AND a.action='EVIDENCE_READ'
            WHERE r.opportunity_id=? AND r.decision IS NULL AND f.status='CLEARED'
                AND f.business_version=b.version AND a.actor_id=?
            """,(r,n) -> 1,listing,actor).isEmpty()) throw new ApiProblem(409, "INSPECTION_REQUIRED");
    }
}
