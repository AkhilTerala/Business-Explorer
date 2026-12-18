package in.eb.opportunities;

import in.eb.ApiProblem;
import in.eb.ListingTypes.*;
import in.eb.Pages.Window;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import static in.eb.opportunities.ManagedListing.*;

@Repository
class ListingRepository {
    private final JdbcTemplate db;
    ListingRepository(JdbcTemplate db) { this.db = db; }

    private static final String SELECT = """
        SELECT o.id,o.business_id,o.type,o.title,o.description,o.content_language,o.locality_id,
            o.expires_at,o.created_at,o.status,o.version,b.name,b.status AS standing,
            j.employment_kind,j.pay_period,j.work_hours,j.skills,p.role,p.ownership_terms,p.profit_terms,
            f.authorization_summary,coalesce(j.pay_min_paise,p.capital_min_paise,f.investment_min_paise) lo,
            coalesce(j.pay_max_paise,p.capital_max_paise,f.investment_max_paise) hi
        FROM opportunity o JOIN business b ON b.id=o.business_id
        LEFT JOIN job_detail j ON j.opportunity_id=o.id
        LEFT JOIN partnership_detail p ON p.opportunity_id=o.id
        LEFT JOIN franchise_detail f ON f.opportunity_id=o.id
        """;

    private static Details terms(ResultSet r, Type type) throws SQLException {
        Long lo = r.getObject("lo", Long.class);
        var value = lo == null ? null : new Money(lo, r.getLong("hi"));
        return switch (type) {
            case JOB -> new Job(r.getString("employment_kind") == null ? null : Employment.valueOf(r.getString("employment_kind")),
                    value, r.getString("pay_period") == null ? null : Period.valueOf(r.getString("pay_period")),
                    r.getString("work_hours"), r.getArray("skills") == null ? null :
                    Arrays.asList((String[]) r.getArray("skills").getArray()));
            case PARTNERSHIP -> new Partner(r.getString("role"), value, r.getString("ownership_terms"), r.getString("profit_terms"));
            case FRANCHISE -> new Franchise(value, r.getString("authorization_summary"));
        };
    }

    private static final RowMapper<ManagedListing> MAP = (r,n) -> {
        Type type = Type.valueOf(r.getString("type"));
        return new ManagedListing(r.getObject("id", UUID.class), r.getObject("business_id", UUID.class),
                r.getString("name"), r.getString("standing"), type, r.getString("title"), r.getString("description"),
                r.getObject("locality_id", UUID.class), r.getString("content_language"), r.getTimestamp("expires_at").toInstant(),
                r.getTimestamp("created_at").toInstant(), r.getString("status"), r.getLong("version"), terms(r, type));
    };

    UUID businessFor(UUID id) {
        return db.query("SELECT business_id FROM opportunity WHERE id=?", (r,n) -> r.getObject(1,UUID.class), id)
                .stream().findFirst().orElseThrow(() -> new ApiProblem(404,"UNAVAILABLE"));
    }

    ManagedListing get(UUID id, boolean lock) {
        return db.query(SELECT + " WHERE o.id=?" + (lock ? " FOR UPDATE OF o" : ""), MAP, id)
                .stream().findFirst().orElseThrow(() -> new ApiProblem(404,"UNAVAILABLE"));
    }

    List<ManagedListing> list(UUID business, Window w) {
        return db.query(SELECT + """
            WHERE o.business_id=? AND (?::timestamptz IS NULL OR (o.created_at,o.id)<(?,?))
            ORDER BY o.created_at DESC,o.id DESC LIMIT ?
            """, MAP, business, w.time(), w.time(), w.id(), w.size());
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
                INSERT INTO franchise_detail(opportunity_id,investment_min_paise,investment_max_paise,authorization_summary)
                VALUES (?,?,?,?) ON CONFLICT (opportunity_id) DO UPDATE SET investment_min_paise=excluded.investment_min_paise,
                investment_max_paise=excluded.investment_max_paise,authorization_summary=excluded.authorization_summary
                """, id,low(f.investment()),high(f.investment()),f.authorizationSummary());
        }
    }
}
