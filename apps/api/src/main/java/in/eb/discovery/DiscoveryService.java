package in.eb.discovery;

import in.eb.Cursor;
import in.eb.ApiProblem;

import static in.eb.discovery.Views.*;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class DiscoveryService {
    private final DiscoveryRepository repository;
    private final Cursor cursor;

    DiscoveryService(DiscoveryRepository repository, Cursor cursor) {
        this.repository = repository;
        this.cursor = cursor;
    }

    Page<Listing> search(DiscoveryQuery query) {
        query.validateTerms();
        var after = cursor.decode(query.cursor(), query.binding());
        var rows = repository.search(query.localityId(), query.businessId(),
                Objects.toString(query.type(), null), query.contentLanguage(),
                Objects.toString(query.employmentType(), null), Objects.toString(query.payPeriod(), null),
                query.min(), query.max(), query.q(), after == null ? null : after.time(),
                after == null ? null : after.id(), query.limit() + 1);
        String next = null;
        if (rows.size() > query.limit()) {
            var last = rows.get(query.limit() - 1);
            next = cursor.encode(new Cursor.Position(last.publishedAt, last.id), query.binding());
        }
        return new Page<>(rows.stream().limit(query.limit()).map(PublicListing::toListing).toList(), next);
    }

    Listing detail(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ApiProblem(404, "UNAVAILABLE")).toListing();
    }

    Page<Locality> localities() {
        return new Page<>(repository.localities(), null);
    }

    Profile profile(UUID id) {
        var row = repository.profile(id).orElseThrow(() -> new ApiProblem(404, "UNAVAILABLE"));
        return new Profile(new Business(id, row.name(), row.sector(), row.sample(), true),
                new Locality(row.localityId(), row.nameEn(), row.nameTe()), row.description(),
                "/api/v1/opportunities?businessId=" + id);
    }
}
