package in.eb.discovery;

import in.eb.discovery.Views.LocalityCount;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SearchRepository {
    record Hit(UUID id, Instant publishedAt, int priority) {}
    record Results(List<LocalityCount> counts, List<Hit> hits) {}

    private final JdbcClient db;

    SearchRepository(JdbcClient db) {
        this.db = db;
    }

    // Compute the public matches once. Only the page is narrowed by locality and cursor.
    private static final String SEARCH = """
        WITH active AS (SELECT id, name_en FROM locality WHERE enabled),
        query_terms AS MATERIALIZED (SELECT eb_prefix_query(NULLIF(:keywords, '')) AS terms),
        matches AS MATERIALIZED (
          SELECT id, locality_id, published_at,
                 CASE WHEN NOT :ranked THEN 0
                      WHEN title_terms @@ terms THEN 3
                      WHEN (title_terms || other_terms) @@ terms THEN 2
                      ELSE 1 END AS priority
          FROM discovery_listing
          CROSS JOIN query_terms
          WHERE (cast(:business AS uuid) IS NULL OR business_id = :business)
            AND (cast(:kind AS text) IS NULL OR type = :kind)
            AND (cast(:language AS text) IS NULL OR content_language = :language)
            AND (cast(:employment AS text) IS NULL OR employment_kind = :employment)
            AND (cast(:period AS text) IS NULL OR pay_period = :period)
            AND (cast(:minimum AS bigint) IS NULL OR max_paise >= :minimum)
            AND (cast(:maximum AS bigint) IS NULL OR min_paise <= :maximum)
            AND (:keywords = '' OR (search_document || other_terms) @@ terms)
        ),
        page AS (
          SELECT m.id, m.published_at, m.priority FROM matches m JOIN active l ON l.id = m.locality_id
          WHERE (:allAreas OR m.locality_id = ANY(cast(:areas AS uuid[])))
            AND (cast(:time AS timestamptz) IS NULL OR
                 (m.priority, m.published_at, m.id) < (:priority, :time, :id))
          ORDER BY m.priority DESC, m.published_at DESC, m.id DESC LIMIT :pageSize
        )
        SELECT l.id AS area, count(m.id) AS hits, l.name_en,
               NULL::uuid AS id, NULL::timestamptz AS published_at, NULL::integer AS priority
        FROM active l LEFT JOIN matches m ON m.locality_id = l.id GROUP BY l.id, l.name_en
        UNION ALL
        SELECT NULL, NULL, NULL, id, published_at, priority FROM page
        ORDER BY name_en ASC NULLS LAST, area, priority DESC, published_at DESC, id DESC
        """;

    Results search(DiscoveryQuery query, Hit after) {
        return db.sql(SEARCH)
            .param("ranked", query.sort() == DiscoveryQuery.Sort.RELEVANCE)
            .param("keywords", query.q()).param("business", query.businessId())
            .param("kind", Objects.toString(query.type(), null)).param("language", query.contentLanguage())
            .param("employment", Objects.toString(query.employmentType(), null))
            .param("period", Objects.toString(query.payPeriod(), null))
            .param("minimum", query.min()).param("maximum", query.max())
            .param("allAreas", query.localityId().isEmpty())
            .param("areas", query.localityId().toArray(UUID[]::new))
            .param("pageSize", query.limit() + 1)
            .param("priority", after == null ? 0 : after.priority())
            .param("time", after == null ? null : Timestamp.from(after.publishedAt()))
            .param("id", after == null ? null : after.id())
            .query(rs -> {
                var counts = new ArrayList<LocalityCount>();
                var hits = new ArrayList<Hit>();
                while (rs.next()) {
                    var area = rs.getObject("area", UUID.class);
                    if (area != null) counts.add(new LocalityCount(area, rs.getLong("hits")));
                    else hits.add(new Hit(rs.getObject("id", UUID.class),
                            rs.getTimestamp("published_at").toInstant(), rs.getInt("priority")));
                }
                return new Results(counts, hits);
            });
    }
}
