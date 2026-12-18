package in.eb.verification;

import in.eb.ApiProblem;
import in.eb.Pages.Page;
import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;

@RestController
@RequestMapping("/api/v1")
class VerificationController {
    record Submission(@NotNull @Size(min = 1, max = 1) List<@NotNull UUID> evidenceIds) {}
    record Verdict(@NotNull VerificationService.Decision decision,
                   @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\p{Cc}&&[^\\n\\r]]*") String reason) {}

    private final VerificationService service;
    VerificationController(VerificationService service) { this.service = service; }

    @PostMapping(value = "/businesses/{id}/evidence", consumes = "multipart/form-data")
    ResponseEntity<Review.Receipt> upload(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestParam String kind, MultipartHttpServletRequest request) throws IOException {
        if (request.getMultiFileMap().size() != 1 || request.getFiles("file").size() != 1)
            throw ApiProblem.invalid("file");
        var file = request.getFiles("file").getFirst();
        if (file.getSize() > 512) throw new ApiProblem(413, "EVIDENCE_TOO_LARGE");
        var receipt = service.attach(actor.id(), id, kind, file.getContentType(), file.getBytes());
        return ResponseEntity.created(URI.create("/api/v1/businesses/" + id + "/evidence/" + receipt.id())).body(receipt);
    }

    @PostMapping("/businesses/{id}/verification-requests")
    ResponseEntity<Review> submit(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag, @Valid @RequestBody Submission input) {
        var result = service.submit(actor.id(), id, tag, input.evidenceIds().getFirst());
        return ResponseEntity.created(URI.create("/api/v1/businesses/" + id + "/verification-requests#" + result.id()))
                .body(result);
    }

    @GetMapping("/businesses/{id}/verification-requests")
    Page<Review> history(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String cursor) {
        return service.history(actor.id(), id, limit, cursor);
    }

    @GetMapping("/admin/verification-requests")
    Page<Review> queue(@AuthenticationPrincipal User actor,
            @RequestParam(defaultValue = "PENDING") Review.Status status,
            @RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String cursor) {
        return service.queue(actor.id(), status, limit, cursor);
    }

    @GetMapping("/admin/verification-requests/{id}")
    ResponseEntity<Review.Detail> detail(@AuthenticationPrincipal User actor, @PathVariable UUID id) {
        return response(service.detail(actor.id(), id));
    }

    @GetMapping("/admin/evidence/{id}/content")
    ResponseEntity<byte[]> evidence(@AuthenticationPrincipal User actor, @PathVariable UUID id) {
        return ResponseEntity.ok().header("Content-Type", "text/plain; charset=us-ascii")
                .header("Content-Disposition", "attachment; filename=\"sample.txt\"")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(service.content(actor.id(), id));
    }

    @PostMapping("/admin/verification-requests/{id}/decision")
    ResponseEntity<Review.Detail> decide(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag, @Valid @RequestBody Verdict input) {
        return response(service.decide(actor.id(), id, tag, input.decision(), input.reason()));
    }

    private ResponseEntity<Review.Detail> response(Review.Detail result) {
        return ResponseEntity.ok().eTag(result.request().etag()).body(result);
    }
}
