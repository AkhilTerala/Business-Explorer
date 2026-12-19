package in.eb.businesses;

import in.eb.*;
import java.util.UUID;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BusinessService {
    private final BusinessRepository businesses;
    private final Pages pages;
    private final Audit audit;
    private final boolean local;

    BusinessService(BusinessRepository businesses, Pages pages, Audit audit, Environment environment) {
        this.businesses = businesses;
        this.pages = pages;
        this.audit = audit;
        local = environment.matchesProfiles("local");
    }

    public void checkLocality(UUID locality) { businesses.checkLocality(locality); }

    Business register(UUID actor, BusinessFields fields) {
        var profile = fields.merge(null);
        businesses.checkLocality(profile.localityId());
        var id = UUID.randomUUID();
        businesses.insert(id, profile, actor, local);
        audit.record(actor, "BUSINESS_REGISTERED", "BUSINESS", id, null, "PENDING");
        audit.record(actor, "OWNER_GRANTED", "BUSINESS", id, null, null);
        return read(id, actor);
    }

    Pages.Page<Business> list(UUID actor, int limit, String cursor) {
        return pages.read(limit, cursor, "owned/" + actor, w -> businesses.list(actor, w),
                b -> new Cursor.Position(b.createdAt(), b.id()));
    }

    public Business read(UUID id, UUID actor) { return businesses.owned(id, actor, false); }
    public Business lockOwner(UUID id, UUID actor) { return businesses.owned(id, actor, true); }

    Business edit(UUID id, UUID actor, String etag, BusinessFields patch) {
        var current = lockOwner(id, actor);
        Versions.require(etag, current.etag());
        current.requireEditable();
        var next = patch.merge(current.profile());
        if (next.equals(current.profile())) return current;
        businesses.checkLocality(next.localityId());
        businesses.edit(id, next);
        audit.record(actor, "PROFILE_EDITED", "BUSINESS", id, current.status(), "PENDING");
        return read(id, actor);
    }

    public void submitted(Business current, UUID actor) {
        businesses.standing(current.id(), "PENDING");
        audit.record(actor, "VERIFICATION_SUBMITTED", "BUSINESS", current.id(), current.status(), "PENDING");
    }

    public void lockForReview(UUID id) { businesses.lock(id); }

    public void reviewed(UUID id, UUID actor, boolean approved) {
        if (!businesses.canDecide(id, actor)) throw new ApiProblem(409, "BUSINESS_LOCKED");
        String next = approved ? "VERIFIED" : "REJECTED";
        businesses.standing(id, next);
        audit.record(actor, "VERIFICATION_DECIDED", "BUSINESS", id, "PENDING", next);
    }

    Business inspect(UUID id, UUID actor) { return businesses.independent(id,actor); }

    public Business suspend(UUID id, UUID actor, String tag, String reason, UUID requestId) {
        inspect(id,actor);
        businesses.lock(id);
        var business=inspect(id,actor);
        Versions.require(tag,business.etag());
        if (!"VERIFIED".equals(business.status())) throw new ApiProblem(409,"BUSINESS_LOCKED");
        businesses.suspend(id,reason.strip());
        audit.record(actor,"BUSINESS_SUSPENDED","BUSINESS",id,"VERIFIED","SUSPENDED",requestId);
        return inspect(id,actor);
    }
}
