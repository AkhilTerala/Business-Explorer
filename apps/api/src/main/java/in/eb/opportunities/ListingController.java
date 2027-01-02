package in.eb.opportunities;

import in.eb.Pages.Page;
import in.eb.ListingTypes.Type;
import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class ListingController {
    private final ListingService service;
    ListingController(ListingService service) { this.service = service; }

    @GetMapping("/businesses/{id}/opportunities")
    OwnerListingPage list(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestParam(required = false) OwnerListingPage.Status status,
            @RequestParam(required = false) Type type,
            @RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String cursor) {
        return service.list(actor.id(), id, status, type, limit, cursor);
    }

    @PostMapping("/businesses/{id}/opportunities")
    ResponseEntity<ManagedListing> create(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @Valid @RequestBody DraftFields input) {
        var result = service.create(actor.id(), id, input);
        return ResponseEntity.created(URI.create("/api/v1/opportunities/" + result.id() + "/management"))
                .eTag(result.tag()).body(result);
    }

    @GetMapping("/opportunities/{id}/management")
    ResponseEntity<ManagedListing> read(@AuthenticationPrincipal User actor, @PathVariable UUID id) {
        return response(service.read(actor.id(), id));
    }

    @PatchMapping("/opportunities/{id}/management")
    ResponseEntity<ManagedListing> edit(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody DraftFields input) {
        return response(service.edit(actor.id(), id, tag, input));
    }

    private ResponseEntity<ManagedListing> response(ManagedListing listing) {
        return ResponseEntity.ok().eTag(listing.tag()).body(listing);
    }

    @PostMapping("/opportunities/{id}/submit")
    ResponseEntity<ManagedListing> submit(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag) {
        return response(service.submit(actor.id(), id, tag));
    }

    @GetMapping("/admin/opportunities")
    Page<ManagedListing> queue(@AuthenticationPrincipal User actor,
            @RequestParam(defaultValue="PENDING") ListingService.QueueStatus status, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) String cursor) {
        return service.queue(actor.id(), status, limit, cursor);
    }

    @GetMapping("/admin/opportunities/{id}")
    ResponseEntity<ManagedListing> review(@AuthenticationPrincipal User actor, @PathVariable UUID id) {
        return response(service.review(actor.id(), id));
    }

    record Verdict(@NotNull ListingService.Decision decision,
                   @NotBlank @Size(max=500) @Pattern(regexp="[^\\p{Cc}&&[^\\n\\r]]*") String reason) {}

    @PostMapping("/admin/opportunities/{id}/decision")
    ResponseEntity<ManagedListing> decision(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Verdict input) {
        return response(service.decide(actor.id(), id, tag, input.decision(), input.reason()));
    }

    record Closure(@NotBlank @Size(max=500) @Pattern(regexp="[^\\p{Cc}&&[^\\n\\r]]*") String reason) {}

    @PostMapping("/opportunities/{id}/close")
    ResponseEntity<ManagedListing> close(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Closure input) {
        return response(service.close(actor.id(), id, tag, input.reason(), false));
    }

    @PostMapping("/admin/opportunities/{id}/close")
    ResponseEntity<ManagedListing> moderate(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Closure input) {
        return response(service.close(actor.id(), id, tag, input.reason(), true));
    }
}
