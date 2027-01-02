package in.eb.applications;

import in.eb.*;
import static in.eb.applications.Application.*;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class ApplicationService {
    record Review(Preview preview, String tag) {}

    private final ApplicationRepository applications;
    private final ApplicantProfiles profiles;
    private final UpdatesRepository updates;
    private final ContactRepository contacts;
    private final OutcomeRepository outcomes;
    private final Audit audit;
    private final Pages pages;

    ApplicationService(ApplicationRepository applications, ApplicantProfiles profiles, UpdatesRepository updates,
                       Audit audit, Pages pages, ContactRepository contacts, OutcomeRepository outcomes) {
        this.applications = applications;
        this.profiles = profiles;
        this.updates = updates;
        this.contacts = contacts;
        this.outcomes = outcomes;
        this.audit = audit;
        this.pages = pages;
    }

    @Transactional(readOnly=true)
    Review preview(UUID actor, UUID listing) {
        var profile = profiles.read(actor,false);
        return new Review(new Preview(profile.candidate(),applications.owns(actor,listing),
                applications.existing(actor,listing)),profile.tag());
    }

    Application apply(UUID actor, UUID listing, String profileTag) {
        applications.lockListing(listing);
        var previous = applications.existing(actor,listing);
        if (previous != null) throw new ApiProblem(409,"APPLICATION_EXISTS",previous);
        if (applications.owns(actor,listing)) throw new ApiProblem(403,"OWN_BUSINESS");
        var profile = profiles.read(actor,true);
        if (profileTag != null) Versions.require(profileTag,profile.tag());
        var id = applications.insert(actor,listing,profile.candidate());
        applications.append(actor,id,null);
        audit.record(actor,"APPLICATION_SUBMITTED","APPLICATION",id,null,Status.SUBMITTED.name());
        return applications.find(actor,id).item();
    }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    TrackingPage list(UUID actor, UUID listing, Status filter, ListingTypes.Type type, String q, int limit, String cursor) {
        if (q.length() > 100 || q.codePoints().anyMatch(Character::isISOControl)) throw ApiProblem.invalid("q");
        var query = q.strip();
        if (listing != null && !applications.owns(actor,listing)) throw new ApiProblem(404,"UNAVAILABLE");
        var scope = "applications/" + actor + "/" + listing + "/" + filter;
        if (type != null || !query.isEmpty()) scope += "/" + type + "/" + query;
        var page = pages.read(limit,cursor,scope,
                w -> applications.list(actor,listing,filter,type,query,w), a -> new Cursor.Position(a.submittedAt(),a.id()));
        var counts = applications.counts(actor,listing,type,query);
        long total = filter == null ? counts.values().stream().mapToLong(Long::longValue).sum() : counts.get(filter);
        return new TrackingPage(page.items(),page.nextCursor(),total,counts);
    }

    // A receipt combines multiple reads. Keep its status, history and permissions at one point in time.
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    Detail detail(UUID actor, UUID id) {
        var access = applications.find(actor,id);
        boolean granted = contacts.latest(access.item()).granted();
        return new Detail(access.item(),access.applicant(),access.verified(),granted,
                granted && ContactService.eligible(access),outcomes.state(access),applications.history(access.item()));
    }

    Detail change(UUID actor, UUID id, String tag, Status next) {
        var access = applications.lock(actor,id);
        Versions.require(tag,access.item().tag());
        if (!access.applicant() && !access.verified()) throw new ApiProblem(409,"VERIFICATION_REQUIRED");
        Status old = access.item().status();
        if (!old.allows(next,access.applicant())) throw new ApiProblem(409,"INVALID_TRANSITION");
        applications.move(id,next,access.applicant());
        applications.append(actor,id,old);
        audit.record(actor,"APPLICATION_STATUS","APPLICATION",id,old.name(),next.name());
        return detail(actor,id);
    }

    @Transactional(readOnly=true)
    Pages.Page<Update> updates(UUID actor, int limit, String cursor, boolean unread) {
        return pages.read(limit,cursor,"updates/" + actor + (unread ? "/unread" : ""),w -> updates.list(actor,w,unread),
                u -> new Cursor.Position(u.createdAt(),u.id()));
    }

    Outcome confirm(UUID actor, UUID id) {
        var access = applications.lock(actor,id);
        if (access.item().status() != Status.ACCEPTED) throw new ApiProblem(409,"NOT_ACCEPTED");
        if (outcomes.record(access,actor)) {
            audit.record(actor,"OUTCOME_ATTESTED","APPLICATION",id,null,null);
        }
        return outcomes.state(access);
    }

    @Transactional(readOnly=true)
    long unreadUpdates(UUID actor) { return updates.unread(actor); }

    long readAllUpdates(UUID actor) {
        updates.readAll(actor);
        return updates.unread(actor);
    }

    Update markRead(UUID actor, UUID id) { return updates.read(actor,id); }
}
