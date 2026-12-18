package in.eb.discovery;

import static in.eb.discovery.Views.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface DiscoveryRepository extends Repository<PublicListing, UUID> {
    Optional<PublicListing> findById(UUID id);
    List<PublicListing> findAllById(Iterable<UUID> ids);

    @Query(value = """
        SELECT * FROM public_listing
        WHERE (cast(:locality AS uuid) IS NULL OR locality_id = :locality)
          AND (cast(:business AS uuid) IS NULL OR business_id = :business)
          AND (cast(:kind AS text) IS NULL OR type = :kind)
          AND (cast(:language AS text) IS NULL OR content_language = :language)
          AND (cast(:employment AS text) IS NULL OR employment_kind = :employment)
          AND (cast(:period AS text) IS NULL OR pay_period = :period)
          AND (cast(:minimum AS bigint) IS NULL OR max_paise >= :minimum)
          AND (cast(:maximum AS bigint) IS NULL OR min_paise <= :maximum)
          AND (:keywords = '' OR search_document @@ plainto_tsquery('simple', eb_search_text(:keywords)))
          AND (cast(:beforeTime AS timestamptz) IS NULL OR (published_at, id) < (:beforeTime, :beforeId))
        ORDER BY published_at DESC, id DESC LIMIT :pageSize
        """, nativeQuery = true)
    List<PublicListing> search(UUID locality, UUID business, String kind, String language,
                               String employment, String period, Long minimum, Long maximum,
                               String keywords, Instant beforeTime, UUID beforeId, int pageSize);

    @Query(value = "SELECT id, name_en, name_te FROM locality WHERE enabled ORDER BY name_en, id",
           nativeQuery = true)
    List<Locality> localities();

    record BusinessRow(UUID id, String name, String sector, boolean sample, String description,
                       UUID localityId, String nameEn, String nameTe) {}

    @Query(value = """
        SELECT b.id, b.name, b.sector, b.sample, b.description, l.id AS locality_id, l.name_en, l.name_te
        FROM business b JOIN locality l ON l.id = b.locality_id
        WHERE b.id = :id AND b.status = 'VERIFIED'
        """, nativeQuery = true)
    Optional<BusinessRow> profile(UUID id);
}
