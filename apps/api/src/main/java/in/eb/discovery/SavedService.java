package in.eb.discovery;

import in.eb.ApiProblem;
import in.eb.Cursor;
import in.eb.Pages;
import in.eb.discovery.SavedRepository.Reference;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class SavedService {
    record Saved(UUID opportunityId, Instant savedAt, Views.Listing listing) {}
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

    @Transactional(readOnly = true)
    Pages.Page<Saved> list(UUID actor, UUID listing, int limit, String cursor) {
        var refs = pages.read(limit, cursor, "saved:" + actor + ":" + listing,
                w -> saved.list(actor, listing, w), r -> new Cursor.Position(r.savedAt(), r.opportunityId()));
        var ids = refs.items().stream().map(Reference::opportunityId).toList();
        var visible = discovery.findAllById(ids).stream()
                .collect(Collectors.toMap(row -> row.id, PublicListing::toListing));
        return new Pages.Page<>(refs.items().stream()
                .map(r -> new Saved(r.opportunityId(), r.savedAt(), visible.get(r.opportunityId()))).toList(),
                refs.nextCursor());
    }
}
