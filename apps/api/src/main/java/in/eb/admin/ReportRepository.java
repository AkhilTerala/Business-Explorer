package in.eb.admin;

import in.eb.ApiProblem;
import in.eb.Pages.Window;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import static in.eb.admin.Report.*;

@Repository
class ReportRepository {
    private final JdbcTemplate db;
    ReportRepository(JdbcTemplate db) { this.db=db; }

    private static final String SUMMARY = """
        SELECT r.id,r.opportunity_id,r.business_id,r.target_name,r.category,r.created_at,r.status,r.disposition
        """;
    private static final String INDEPENDENT = """
        FROM report r LEFT JOIN opportunity o ON o.id=r.opportunity_id
        WHERE r.reporter_id<>? AND NOT EXISTS (
          SELECT 1 FROM business_owner WHERE business_id=coalesce(r.business_id,o.business_id) AND account_id=?)
        """;
    private static final String PAGE = """
        AND (?::timestamptz IS NULL OR (r.created_at,r.id)<(?,?))
        ORDER BY r.created_at DESC,r.id DESC LIMIT ?
        """;

    private Receipt receipt(ResultSet r, int row) throws SQLException {
        UUID listing=r.getObject("opportunity_id",UUID.class);
        String result=r.getString("disposition");
        return new Receipt(r.getObject("id",UUID.class),listing==null ? Target.BUSINESS : Target.OPPORTUNITY,
                listing==null ? r.getObject("business_id",UUID.class) : listing,r.getString("target_name"),
                Category.valueOf(r.getString("category")),r.getTimestamp("created_at").toInstant(),
                Status.valueOf(r.getString("status")),result==null ? null : Disposition.valueOf(result));
    }

    Receipt create(UUID actor, Complaint input) {
        boolean listing=input.targetType()==Target.OPPORTUNITY;
        // Former applicants may still report the immutable offer after closure or expiry.
        var name=listing ? db.query("""
            SELECT title FROM opportunity o WHERE o.id=? AND
            (EXISTS (SELECT 1 FROM public_listing WHERE id=o.id)
             OR EXISTS (SELECT 1 FROM application WHERE opportunity_id=o.id AND seeker_id=?))
            """, (r,n)->r.getString(1),input.targetId(),actor)
            : db.query("SELECT name FROM business WHERE id=? AND status='VERIFIED'",
                (r,n)->r.getString(1),input.targetId());
        if (name.isEmpty()) throw new ApiProblem(404,"UNAVAILABLE");
        return db.query("""
            INSERT INTO report(reporter_id,opportunity_id,business_id,target_name,category,private_description)
            VALUES (?,?,?,?,?,?) ON CONFLICT DO NOTHING RETURNING *
            """,this::receipt,actor,listing?input.targetId():null,listing?null:input.targetId(),
                name.getFirst(),input.reason().name(),input.description().strip()).stream()
                .findFirst().orElseThrow(()->new ApiProblem(409,"REPORT_OPEN"));
    }

    List<Receipt> mine(UUID actor, Window w) {
        return db.query(SUMMARY+" FROM report r WHERE r.reporter_id=? "+PAGE,
                this::receipt,actor,w.time(),w.time(),w.id(),w.size());
    }

    List<Receipt> queue(UUID actor, Status status, UUID target, Window w) {
        return db.query(SUMMARY+INDEPENDENT+"""
            AND r.status=? AND (?::uuid IS NULL OR coalesce(r.opportunity_id,r.business_id)=?)
            """+PAGE,this::receipt,actor,actor,status.name(),target,target,w.time(),w.time(),w.id(),w.size());
    }

    Case detail(UUID actor, UUID id, boolean lock) {
        return db.query(SUMMARY+"""
            ,coalesce(o.business_id,r.business_id) subject,r.private_description,r.version,r.resolution,
            r.action,r.resolved_at,r.request_id
            """+INDEPENDENT+" AND r.id=? "+(lock?"FOR UPDATE OF r":""),(r,n)->{
            var at=r.getTimestamp("resolved_at");
            return new Case(receipt(r,n),r.getObject("subject",UUID.class),r.getString("private_description"),
                    r.getLong("version"),r.getString("resolution"),r.getString("action"),
                    at==null ? null : at.toInstant(),r.getObject("request_id",UUID.class));
        },actor,actor,id).stream().findFirst().orElseThrow(()->new ApiProblem(404,"UNAVAILABLE"));
    }

    void resolve(UUID actor, UUID id, Decision decision, UUID reference) {
        db.update("""
            UPDATE report SET status='RESOLVED',disposition=?,resolution=?,action=?,decided_by=?,
                resolved_at=clock_timestamp(),version=version+1,request_id=? WHERE id=? AND status='OPEN'
            """,decision.disposition().name(),decision.reason().strip(),decision.action().name(),actor,reference,id);
    }
}
