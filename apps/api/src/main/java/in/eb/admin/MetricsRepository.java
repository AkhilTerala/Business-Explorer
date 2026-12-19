package in.eb.admin;

import in.eb.ListingTypes.Type;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class MetricsRepository {
    record Overview(long verifications, long reviews, long verified, long seekers, long openReports, Long oldestHours) {}
    record Activity(long live, long businesses, long applications, long unanswered, Double medianMinutes,
                    long jobs, long partnerships, long franchises, Long matchedIn30Days, long reports, long substantiated) {}

    private final JdbcClient db;
    MetricsRepository(JdbcClient db) { this.db = db; }

    boolean enabled(UUID area) {
        return db.sql("SELECT EXISTS(SELECT 1 FROM locality WHERE id=? AND enabled)")
                .param(area).query(Boolean.class).single();
    }

    Overview overview(UUID actor) {
        return db.sql("""
            WITH mine AS (SELECT business_id FROM business_owner WHERE account_id=:actor),
                 inbox AS (SELECT r.created_at FROM report r LEFT JOIN opportunity o ON o.id=r.opportunity_id
                    WHERE r.reporter_id<>:actor AND r.status='OPEN'
                    AND coalesce(o.business_id,r.business_id) NOT IN (SELECT business_id FROM mine))
            SELECT (SELECT count(*) FROM verification_case WHERE status='PENDING'
                       AND business_id NOT IN (SELECT business_id FROM mine)) verifications,
                   (SELECT count(*) FROM opportunity WHERE status='PENDING'
                       AND business_id NOT IN (SELECT business_id FROM mine)) reviews,
                   (SELECT count(*) FROM business WHERE status='VERIFIED') verified,
                   (SELECT count(*) FROM account_role WHERE role='SEEKER') seekers,
                   (SELECT count(*) FROM inbox) open_reports,
                   (SELECT floor(extract(epoch FROM statement_timestamp()-min(created_at))/3600)::bigint FROM inbox) oldest_hours
            """).param("actor",actor).query(Overview.class).single();
    }

    Activity activity(OffsetDateTime start, OffsetDateTime end, UUID area, Type type) {
        // Outcomes belong to the later confirmation date, even for older applications or closed offers.
        return db.sql("""
            WITH scope AS NOT MATERIALIZED (
                SELECT id,type FROM opportunity
                WHERE (:area::uuid IS NULL OR locality_id=:area) AND (:type::text IS NULL OR type=:type)
            ), supply AS (
                SELECT count(*) live,count(DISTINCT p.business_id) businesses
                FROM public_listing p JOIN scope s USING(id)
            ), cohort AS (
                SELECT count(*) applications, count(*) FILTER (WHERE first_owner_response_at IS NULL) unanswered,
                    percentile_cont(0.5) WITHIN GROUP (ORDER BY
                        extract(epoch FROM (first_owner_response_at-submitted_at))/60.0) median_minutes,
                    CASE WHEN :endAt::timestamptz + interval '720 hours' <= statement_timestamp() THEN
                        count(*) FILTER (WHERE c.confirmed_at<=a.submitted_at+interval '720 hours')
                    END "matchedIn30Days"
                FROM application a JOIN scope s ON s.id=a.opportunity_id
                LEFT JOIN confirmed_outcome c ON a.id=c.application_id
                WHERE a.submitted_at>=:startAt AND a.submitted_at<:endAt
            ), complaints AS (
                SELECT count(*) reports,count(*) FILTER (WHERE disposition='SUBSTANTIATED') substantiated
                FROM report r LEFT JOIN business b ON b.id=r.business_id
                WHERE r.created_at>=:startAt AND r.created_at<:endAt AND (
                    EXISTS(SELECT 1 FROM scope WHERE id=r.opportunity_id)
                    OR (b.id IS NOT NULL AND :type::text IS NULL AND (:area::uuid IS NULL OR b.locality_id=:area)))
            ), outcomes AS (
                SELECT count(*) FILTER (WHERE type='JOB') jobs,
                       count(*) FILTER (WHERE type='PARTNERSHIP') partnerships,
                       count(*) FILTER (WHERE type='FRANCHISE') franchises
                FROM confirmed_outcome c JOIN application a ON a.id=c.application_id
                JOIN scope s ON s.id=a.opportunity_id
                WHERE c.confirmed_at>=:startAt AND c.confirmed_at<:endAt
            )
            SELECT * FROM supply CROSS JOIN cohort CROSS JOIN outcomes CROSS JOIN complaints
            """).param("area",area).param("type",type==null ? null : type.name())
                .param("startAt",start).param("endAt",end).query(Activity.class).single();
    }
}
