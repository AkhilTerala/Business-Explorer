package in.eb.verification;

import in.eb.*;
import in.eb.businesses.BusinessService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class VerificationService {
    enum Decision { APPROVE, REJECT }
    private final VerificationRepository reviews;
    private final BusinessService businesses;
    private final Optional<EvidenceStore> store;
    private final Pages pages;
    private final Audit audit;

    VerificationService(VerificationRepository reviews, BusinessService businesses,
                        Optional<EvidenceStore> store, Pages pages, Audit audit) {
        this.reviews = reviews;
        this.businesses = businesses;
        this.store = store;
        this.pages = pages;
        this.audit = audit;
    }

    private EvidenceStore storage() {
        return store.orElseThrow(() -> new ApiProblem(503, "EVIDENCE_UNAVAILABLE"));
    }

    private static byte[] hash(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    Review.Receipt attach(UUID actor, UUID id, String kind, String type, byte[] bytes) {
        var business = businesses.lockOwner(id, actor);
        boolean franchise = "SAMPLE_FRANCHISE".equals(kind);
        if (franchise) {
            if (!"VERIFIED".equals(business.status())) throw new ApiProblem(409, "VERIFICATION_REQUIRED");
        } else {
            business.requireSubmission();
        }
        if (!business.sample() || store.isEmpty()) throw new ApiProblem(503, "EVIDENCE_UNAVAILABLE");
        if (!franchise && !"SAMPLE_REGISTRATION".equals(kind)) throw ApiProblem.invalid("kind");
        var header = franchise ? "EB SAMPLE FRANCHISE" : "EB SAMPLE REGISTRATION";
        var expected = (header + "\n" + id + "\n" + business.version() + "\n")
                .getBytes(StandardCharsets.US_ASCII);
        if (!"text/plain".equals(type) || !MessageDigest.isEqual(bytes, expected)) throw ApiProblem.invalid("file");
        UUID key = UUID.randomUUID(), file = UUID.randomUUID();
        reviews.register(actor, business, file, key, kind, hash(bytes), bytes.length);
        storage().put(key, bytes);
        audit.record(actor, "EVIDENCE_CLEARED", "FILE", file, null, "CLEARED");
        return new Review.Receipt(file, "CLEARED");
    }

    Review submit(UUID actor, UUID id, String tag, UUID file) {
        var business = businesses.lockOwner(id, actor);
        business.requireSubmission();
        Versions.require(tag, business.etag());
        var request = reviews.submit(actor, business, file);
        businesses.submitted(business, actor);
        audit.record(actor, "REQUEST_CREATED", "VERIFICATION", request.id(), null, "PENDING");
        return request;
    }

    Pages.Page<Review> history(UUID actor, UUID id, int limit, String cursor) {
        businesses.read(id, actor);
        return pages.read(limit, cursor, "history/" + actor + "/" + id, w -> reviews.history(id, w),
                r -> new Cursor.Position(r.submittedAt(), r.id()));
    }

    Pages.Page<Review> queue(UUID reviewer, Review.Status status, int limit, String cursor) {
        return pages.read(limit, cursor, "queue/" + reviewer + "/" + status, w -> reviews.queue(reviewer, status, w),
                r -> new Cursor.Position(r.submittedAt(), r.id()));
    }

    Review.Detail detail(UUID reviewer, UUID id) { return reviews.detail(id, reviewer, false); }

    byte[] content(UUID reviewer, UUID file) {
        var ref = reviews.evidence(file, reviewer);
        byte[] bytes = storage().read(ref.key());
        if (!MessageDigest.isEqual(hash(bytes), ref.digest())) throw new ApiProblem(503, "EVIDENCE_UNAVAILABLE");
        audit.record(reviewer, "EVIDENCE_READ", "FILE", file, null, null);
        return bytes;
    }

    Review.Detail decide(UUID reviewer, UUID id, String tag, Decision decision, String reason) {
        var business = detail(reviewer, id).request().businessId();
        businesses.lockForReview(business);
        var current = reviews.detail(id, reviewer, true);
        Versions.require(tag, current.request().etag());
        if (current.request().status() != Review.Status.PENDING) throw new ApiProblem(409, "REVIEW_COMPLETE");
        if (!reviews.inspected(current.evidenceId(), reviewer)) throw new ApiProblem(409, "INSPECTION_REQUIRED");
        boolean approved = decision == Decision.APPROVE;
        businesses.reviewed(business, reviewer, approved);
        var status = approved ? Review.Status.APPROVED : Review.Status.REJECTED;
        var result = reviews.decide(id, reviewer, status, reason.strip());
        audit.record(reviewer, "REQUEST_DECIDED", "VERIFICATION", id, "PENDING", status.name());
        return new Review.Detail(result, current.evidenceId());
    }
}
