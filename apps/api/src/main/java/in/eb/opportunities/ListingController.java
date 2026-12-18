package in.eb.opportunities;

import in.eb.Pages.Page;
import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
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
    Page<ManagedListing> list(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String cursor) {
        return service.list(actor.id(), id, limit, cursor);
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
}
