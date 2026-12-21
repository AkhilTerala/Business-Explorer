package in.eb.discovery;

import in.eb.discovery.Views.LocalityCount;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SearchRepository {
    record Hit(UUID id, Instant publishedAt, int priority) {}

    private final JdbcClient db;

    SearchRepository(JdbcClient db) {
        this.db = db;
    }

    private static final String MATCHES = """
        WITH matches AS (
          SELECT id, locality_id, published_at,
                 CASE WHEN NOT :ranked THEN 0
                      WHEN title_terms @@ terms THEN 3
                      WHEN (title_terms || other_terms) @@ terms THEN 2
                      ELSE 1 END AS priority
          FROM discovery_listing
          CROSS JOIN (SELECT eb_prefix_query(:keywords) AS terms) q
          WHERE (cast(:business AS uuid) IS NULL OR business_id = :business)
            AND (cast(:kind AS text) IS NULL OR type = :kind)
            AND (cast(:language AS text) IS NULL OR content_language = :language)
            AND (cast(:employment AS text) IS NULL OR employment_kind = :employment)
            AND (cast(:period AS text) IS NULL OR pay_period = :period)
            AND (cast(:minimum AS bigint) IS NULL OR max_paise >= :minimum)
            AND (cast(:maximum AS bigint) IS NULL OR min_paise <= :maximum)
            AND (:keywords = '' OR (search_document || other_terms) @@ terms)
        )
        """;

    private JdbcClient.StatementSpec matches(DiscoveryQuery query, String select) {
        return db.sql(MATCHES + select)
            .param("ranked", query.sort() == DiscoveryQuery.Sort.RELEVANCE)
            .param("keywords", query.q()).param("business", query.businessId())
            .param("kind", Objects.toString(query.type(), null)).param("language", query.contentLanguage())
            .param("employment", Objects.toString(query.employmentType(), null))
            .param("period", Objects.toString(query.payPeriod(), null))
            .param("minimum", query.min()).param("maximum", query.max());
    }

    List<LocalityCount> counts(DiscoveryQuery query) {
        return matches(query, """
            SELECT l.id, count(m.id) AS hits FROM locality l
            LEFT JOIN matches m ON m.locality_id = l.id
            WHERE l.enabled GROUP BY l.id ORDER BY l.name_en, l.id
            """).query((rs, i) -> new LocalityCount(rs.getObject("id", UUID.class), rs.getLong("hits"))).list();
    }

    List<Hit> search(DiscoveryQuery query, Hit after, List<UUID> areas) {
        if (areas.isEmpty()) return List.of();
        return matches(query, """
            SELECT id, published_at, priority FROM matches
            WHERE locality_id IN (:areas)
              AND (cast(:time AS timestamptz) IS NULL OR
                   (priority, published_at, id) < (:priority, :time, :id))
            ORDER BY priority DESC, published_at DESC, id DESC LIMIT :pageSize
            """)
            .param("areas", areas).param("pageSize", query.limit() + 1)
            .param("priority", after == null ? 0 : after.priority())
            .param("time", after == null ? null : Timestamp.from(after.publishedAt()))
            .param("id", after == null ? null : after.id())
            .query((rs, i) -> new Hit(rs.getObject("id", UUID.class),
                    rs.getTimestamp("published_at").toInstant(), rs.getInt("priority"))).list();
    }
}
