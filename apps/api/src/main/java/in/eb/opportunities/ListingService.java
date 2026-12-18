package in.eb.opportunities;

import in.eb.*;
import in.eb.businesses.BusinessService;
import jakarta.validation.Validator;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional
class ListingService {
    private final BusinessService businesses;
    private final ListingRepository listings;
    private final Audit audit;
    private final Pages pages;
    private final JsonMapper json;
    private final Validator validator;

    ListingService(BusinessService businesses, ListingRepository listings, Audit audit, Pages pages,
                   JsonMapper json, Validator validator) {
        this.businesses = businesses;
        this.listings = listings;
        this.audit = audit;
        this.pages = pages;
        this.json = json;
        this.validator = validator;
    }

    Pages.Page<ManagedListing> list(UUID actor, UUID business, int limit, String cursor) {
        businesses.read(business, actor);
        return pages.read(limit, cursor, "listings/" + actor + "/" + business,
                w -> listings.list(business, w), l -> new Cursor.Position(l.createdAt(), l.id()));
    }

    ManagedListing read(UUID actor, UUID id) {
        businesses.read(listings.businessFor(id), actor);
        return listings.get(id, false);
    }

    private void lockOwner(UUID actor, UUID business) {
        if ("SUSPENDED".equals(businesses.lockOwner(business, actor).status()))
            throw new ApiProblem(409, "BUSINESS_LOCKED");
    }

    ManagedListing create(UUID actor, UUID business, DraftFields input) {
        lockOwner(actor, business);
        var draft = input.resolve(null, json, validator);
        businesses.checkLocality(draft.localityId());
        var id = UUID.randomUUID();
        listings.insert(id, business, actor, draft);
        audit.record(actor, "DRAFT_CREATED", "OPPORTUNITY", id, null, "DRAFT");
        return listings.get(id, false);
    }

    ManagedListing edit(UUID actor, UUID id, String tag, DraftFields input) {
        lockOwner(actor, listings.businessFor(id));
        var current = listings.get(id, true);
        Versions.require(tag, current.tag());
        if (!"DRAFT".equals(current.status())) throw new ApiProblem(409, "LISTING_LOCKED");
        var draft = input.resolve(current, json, validator);
        businesses.checkLocality(draft.localityId());
        listings.edit(id, draft);
        audit.record(actor, "DRAFT_EDITED", "OPPORTUNITY", id, "DRAFT", "DRAFT");
        return listings.get(id, false);
    }
}
