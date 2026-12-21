package in.eb.discovery;

import static in.eb.discovery.Views.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface DiscoveryRepository extends Repository<PublicListing, UUID> {
    Optional<PublicListing> findById(UUID id);
    List<PublicListing> findAllById(Iterable<UUID> ids);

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
