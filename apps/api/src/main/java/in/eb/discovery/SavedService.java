package in.eb.discovery;

import in.eb.ApiProblem;
import in.eb.Cursor;
import in.eb.ListingTypes.Type;
import in.eb.Pages;
import in.eb.discovery.SavedRepository.Reference;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
class SavedService {
    enum Availability { ALL, AVAILABLE, UNAVAILABLE }
    record Saved(UUID opportunityId, Instant savedAt, Views.Listing listing) {}
    record SavedPage(List<Saved> items, String nextCursor, long total) {}
    private final SavedRepository saved;
    private final DiscoveryRepository discovery;
    private final Pages pages;

    SavedService(SavedRepository saved, DiscoveryRepository discovery, Pages pages) {
        this.saved = saved;
        this.discovery = discovery;
        this.pages = pages;
    }

    @Transactional
    void save(UUID actor, UUID id) {
        if (!saved.save(actor, id)) throw new ApiProblem(404, "UNAVAILABLE");
    }

    @Transactional
    void remove(UUID actor, UUID id) { saved.remove(actor, id); }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    SavedPage list(UUID actor, UUID listing, Availability availability, Type type, int limit, String cursor) {
        var scope = "saved:" + actor + ":" + listing;
        if (availability != Availability.ALL || type != null) scope += ":" + availability + ":" + type;
        var refs = pages.read(limit, cursor, scope,
                w -> saved.list(actor, listing, availability, type, w), r -> new Cursor.Position(r.savedAt(), r.opportunityId()));
        var ids = refs.items().stream().map(Reference::opportunityId).toList();
        var visible = discovery.findAllById(ids).stream()
                .collect(Collectors.toMap(row -> row.id, PublicListing::toListing));
        // A deadline can pass between the reference query and public projection read.
        var items = refs.items().stream()
                .map(r -> new Saved(r.opportunityId(), r.savedAt(), visible.get(r.opportunityId())))
                .filter(r -> availability != Availability.AVAILABLE || r.listing() != null)
                .filter(r -> availability != Availability.UNAVAILABLE || r.listing() == null)
                .filter(r -> type == null || r.listing() != null && r.listing().type() == type)
                .toList();
        return new SavedPage(items, refs.nextCursor(), saved.count(actor, listing, availability, type));
    }
}
