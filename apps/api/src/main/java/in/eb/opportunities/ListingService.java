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
public class ListingService {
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

    OwnerListingPage list(UUID actor, UUID business, OwnerListingPage.Status status, ListingTypes.Type type,
                          int limit, String cursor) {
        businesses.read(business, actor);
        var scope = "listings/" + actor + "/" + business;
        if (status != null || type != null) scope += "/" + status + "/" + type;
        var page = pages.read(limit, cursor, scope,
                w -> listings.list(business, status, type, w), l -> new Cursor.Position(l.createdAt(), l.id()));
        var counts = listings.counts(business, type);
        long total = status == null ? counts.values().stream().mapToLong(Long::longValue).sum() : counts.get(status);
        return new OwnerListingPage(page.items(), page.nextCursor(), total, counts);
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
        if (draft.details() instanceof ManagedListing.Franchise f) listings.checkEvidence(business, f.authorizationEvidenceId());
        var id = UUID.randomUUID();
        listings.insert(id, business, actor, draft);
        audit.record(actor, "DRAFT_CREATED", "OPPORTUNITY", id, null, "DRAFT");
        return listings.get(id, false);
    }

    ManagedListing edit(UUID actor, UUID id, String tag, DraftFields input) {
        var business = listings.businessFor(id);
        lockOwner(actor, business);
        var current = listings.get(id, true);
        Versions.require(tag, current.tag());
        if (!"DRAFT".equals(current.status())) throw new ApiProblem(409, "LISTING_LOCKED");
        var draft = input.resolve(current, json, validator);
        businesses.checkLocality(draft.localityId());
        if (draft.details() instanceof ManagedListing.Franchise f) listings.checkEvidence(business, f.authorizationEvidenceId());
        listings.edit(id, draft);
        audit.record(actor, "DRAFT_EDITED", "OPPORTUNITY", id, "DRAFT", "DRAFT");
        return listings.get(id, false);
    }

    ManagedListing submit(UUID actor, UUID id, String tag) {
        lockOwner(actor, listings.businessFor(id));
        var item = listings.get(id, true);
        Versions.require(tag, item.tag());
        if (!"DRAFT".equals(item.status())) throw new ApiProblem(409, "LISTING_LOCKED");
        PublishingRules.validate(item);
        businesses.checkLocality(item.localityId());
        UUID file = item.details() instanceof ManagedListing.Franchise f ? f.authorizationEvidenceId() : null;
        listings.checkEvidence(item.businessId(), file);
        listings.submit(item, actor, file);
        audit.record(actor, "LISTING_SUBMITTED", "OPPORTUNITY", id, "DRAFT", "PENDING");
        return listings.get(id, false);
    }

    enum QueueStatus { PENDING, PUBLISHED }

    Pages.Page<ManagedListing> queue(UUID actor, QueueStatus status, int limit, String cursor) {
        if (status == QueueStatus.PUBLISHED) {
            return pages.read(limit, cursor, "published/" + actor, w -> listings.published(actor,w),
                    item -> new Cursor.Position(item.publishedAt(),item.id()));
        }
        return pages.read(limit, cursor, "moderation/" + actor, w -> listings.queue(actor,w),
                item -> new Cursor.Position(item.submittedAt(),item.id()));
    }

    ManagedListing review(UUID actor, UUID id) {
        listings.independent(id, actor);
        return listings.get(id, false);
    }

    enum Decision { PUBLISH, RETURN }

    ManagedListing decide(UUID actor, UUID id, String tag, Decision decision, String reason) {
        businesses.lockForReview(listings.businessFor(id));
        listings.independent(id, actor);
        var item = listings.get(id, true);
        Versions.require(tag, item.tag());
        if (!"PENDING".equals(item.status())) throw new ApiProblem(409, "LISTING_LOCKED");
        boolean publish = decision == Decision.PUBLISH;
        if (publish) {
            PublishingRules.validate(item);
            businesses.checkLocality(item.localityId());
            if (item.details() instanceof ManagedListing.Franchise) listings.requireInspection(actor, id);
        }
        listings.decide(item, actor, publish, reason.strip());
        audit.record(actor, "LISTING_REVIEWED", "OPPORTUNITY", id, "PENDING", publish ? "PUBLISHED" : "DRAFT");
        return listings.get(id, false);
    }

    ManagedListing close(UUID actor, UUID id, String tag, String reason, boolean moderator) {
        return close(actor,id,tag,reason,moderator,UUID.randomUUID());
    }

    public void closeReported(UUID actor, UUID id, String tag, String reason, UUID requestId) {
        close(actor,id,tag,reason,true,requestId);
    }

    private ManagedListing close(UUID actor, UUID id, String tag, String reason, boolean moderator, UUID requestId) {
        var business = listings.businessFor(id);
        if (moderator) {
            businesses.lockForReview(business);
            listings.independent(id, actor);
        } else {
            lockOwner(actor, business);
        }
        var item = listings.get(id, true);
        Versions.require(tag, item.tag());
        listings.close(id, reason.strip());
        audit.record(actor, moderator ? "MODERATOR_CLOSED" : "OWNER_CLOSED", "OPPORTUNITY", id, "PUBLISHED", "CLOSED", requestId);
        return listings.get(id, false);
    }
}
