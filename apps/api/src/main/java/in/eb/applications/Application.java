package in.eb.applications;

import in.eb.ListingTypes.Type;
import in.eb.Versions;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

record Application(UUID id, UUID opportunityId, UUID businessId, String businessName, Type type,
                   String title, Candidate candidate, Instant submittedAt, Status status, long version) {
    record Candidate(String displayName, List<String> skills) {}
    record Preview(Candidate candidate, boolean owner, UUID existingId) {}
    record TrackingPage(List<Application> items, String nextCursor, long total, Map<Status, Long> statusCounts) {}
    record Event(Status status, Instant recordedAt) {}
    record Outcome(boolean ownConfirmed, boolean bothConfirmed, Instant confirmedAt) {}
    record Detail(Application application, boolean applicant, boolean verified, boolean contactGranted,
                  boolean contactAvailable, Outcome outcome, List<Event> history) {}
    record Update(UUID id, UUID applicationId, String title, Status status, Instant createdAt, Instant readAt) {}

    String tag() { return Versions.tag(id, version); }

    enum Status {
        SUBMITTED, SHORTLISTED, ACCEPTED, REJECTED, WITHDRAWN;

        boolean allows(Status next, boolean applicant) {
            if (this != SUBMITTED && this != SHORTLISTED) return false;
            if (applicant) return next == WITHDRAWN;
            return next == REJECTED || (this == SUBMITTED ? next == SHORTLISTED : next == ACCEPTED);
        }
    }
}
