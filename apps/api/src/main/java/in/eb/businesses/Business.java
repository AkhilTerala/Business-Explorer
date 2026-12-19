package in.eb.businesses;

import in.eb.ApiProblem;
import in.eb.Versions;
import java.time.Instant;
import java.util.UUID;

public record Business(UUID id, BusinessProfile profile, String status, boolean sample, Instant createdAt,
                       long version, UUID pendingRequestId, String suspensionReason) {
    public String etag() { return Versions.tag(id, version); }

    void requireEditable() {
        if ("SUSPENDED".equals(status) || pendingRequestId != null)
            throw new ApiProblem(409, "BUSINESS_LOCKED");
    }

    public void requireSubmission() {
        if (pendingRequestId != null) throw new ApiProblem(409, "REVIEW_PENDING", pendingRequestId);
        requireEditable();
        if ("VERIFIED".equals(status)) throw new ApiProblem(409, "ALREADY_VERIFIED");
    }
}
