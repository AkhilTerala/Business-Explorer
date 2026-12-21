package in.eb.discovery;

import in.eb.Cursor;
import in.eb.discovery.SearchRepository.Hit;
import in.eb.ApiProblem;

import static in.eb.discovery.Views.*;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class DiscoveryService {
    private final DiscoveryRepository repository;
    private final Cursor cursor;
    private final SearchRepository searches;

    DiscoveryService(DiscoveryRepository repository, Cursor cursor, SearchRepository searches) {
        this.repository = repository;
        this.cursor = cursor;
        this.searches = searches;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    SearchPage search(DiscoveryQuery query) {
        query.validateTerms();
        var after = decode(query);
        var counts = searches.counts(query);
        var selected = counts.stream().filter(c -> query.localityId().isEmpty()
                || query.localityId().contains(c.localityId())).toList();
        if (selected.size() < query.localityId().size()) throw ApiProblem.invalid("localityId");
        long total = selected.stream().mapToLong(LocalityCount::count).sum();
        var hits = searches.search(query, after, selected.stream().map(LocalityCount::localityId).toList());
        String next = hits.size() > query.limit() ? encode(hits.get(query.limit() - 1), query) : null;
        var ids = hits.stream().limit(query.limit()).map(Hit::id).toList();
        // Load the public DTOs in one batch. A deadline can pass between statements.
        var listings = repository.findAllById(ids).stream()
                .collect(Collectors.toMap(row -> row.id, PublicListing::toListing));
        var items = ids.stream().map(listings::get).filter(Objects::nonNull).toList();
        return new SearchPage(items, next, total, counts);
    }

    private String encode(Hit hit, DiscoveryQuery query) {
        var position = new Cursor.Position(hit.publishedAt(), hit.id());
        String prefix = hit.priority() == 0 ? "" : Integer.toString(hit.priority());
        return prefix + cursor.encode(position, query.binding(hit.priority()));
    }

    private Hit decode(DiscoveryQuery query) {
        String token = query.cursor();
        if (token == null) return null;
        int priority = 0;
        if (query.sort() == DiscoveryQuery.Sort.RELEVANCE) {
            if (!token.matches("[1-3][A-Za-z0-9_-]{80}")) throw new ApiProblem(400, "INVALID_CURSOR");
            priority = token.charAt(0) - '0';
            token = token.substring(1);
        }
        var position = cursor.decode(token, query.binding(priority));
        return new Hit(position.id(), position.time(), priority);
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
