package in.eb.applications;

import in.eb.ApiProblem;
import in.eb.Audit;
import in.eb.Versions;
import in.eb.identity.VerifiedPhone;
import in.eb.applications.ApplicationRepository.Participant;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class ContactService {
    static final String NOTICE = "phone-introduction-v1";
    record Consent(boolean granted, boolean eligible, String businessName, String noticeVersion,
                   String phone, Instant changedAt) {}
    record Versioned(Consent value, String tag) {}
    record Disclosure(String phone) {}

    private final ApplicationRepository applications;
    private final ContactRepository contacts;
    private final VerifiedPhone phones;
    private final Audit audit;

    ContactService(ApplicationRepository applications, ContactRepository contacts, VerifiedPhone phones, Audit audit) {
        this.applications = applications;
        this.contacts = contacts;
        this.phones = phones;
        this.audit = audit;
    }

    static boolean eligible(Participant p) {
        return p.verified() && switch (p.item().status()) {
            case SUBMITTED, SHORTLISTED, ACCEPTED -> true;
            case WITHDRAWN, REJECTED -> false;
        };
    }

    private Participant applicant(UUID actor, UUID id) {
        var p = applications.lock(actor,id);
        if (!p.applicant()) throw new ApiProblem(404,"UNAVAILABLE");
        return p;
    }

    private Versioned response(Participant p, ContactRepository.State state, boolean preview) {
        String phone = preview && eligible(p) && !state.granted() ? phones.read(p.seeker()) : null;
        String business = p.verified() ? state.business() : p.item().businessName();
        return new Versioned(new Consent(state.granted(),eligible(p),business,NOTICE,phone,state.changedAt()),
                state.tag(p.item().id()));
    }

    Versioned read(UUID actor, UUID id) {
        var p = applicant(actor,id);
        return response(p,contacts.latest(p.item()),true);
    }

    Versioned update(UUID actor, UUID id, String tag, boolean grant, String notice) {
        var p = applicant(actor,id);
        var state = contacts.latest(p.item());
        Versions.require(tag,state.tag(id));
        if (grant && !NOTICE.equals(notice)) throw ApiProblem.invalid("noticeVersion");
        if (grant && !eligible(p)) throw new ApiProblem(409,"CONTACT_INELIGIBLE");
        if (grant != state.granted()) {
            contacts.append(id,actor,state.version()+1,grant,grant ? NOTICE : state.notice());
            audit.record(actor,grant ? "CONTACT_GRANTED" : "CONTACT_REVOKED","APPLICATION",id,null,null);
            state = contacts.latest(p.item());
        }
        return response(p,state,false);
    }

    Disclosure reveal(UUID actor, UUID id) {
        var p = applications.lock(actor,id);
        if (p.applicant() || !eligible(p) || !contacts.latest(p.item()).granted())
            throw new ApiProblem(403,"CONTACT_UNAVAILABLE");
        var result = new Disclosure(phones.read(p.seeker()));
        audit.record(actor,"CONTACT_REVEALED","APPLICATION",id,null,null);
        return result;
    }
}
