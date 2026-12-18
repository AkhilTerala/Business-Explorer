package in.eb.verification;

import in.eb.Versions;
import in.eb.businesses.BusinessProfile;
import java.time.Instant;
import java.util.UUID;

record Review(UUID id, UUID businessId, BusinessProfile profile, Instant submittedAt,
              Status status, Instant decidedAt, String reason, long version) {
    enum Status { PENDING, APPROVED, REJECTED }
    record Detail(Review request, UUID evidenceId) {}
    record Receipt(UUID id, String status) {}

    String etag() { return Versions.tag(id, version); }
}
