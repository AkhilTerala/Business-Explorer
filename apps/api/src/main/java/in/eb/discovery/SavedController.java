package in.eb.discovery;

import in.eb.ListingTypes.Type;
import in.eb.identity.SessionStore.User;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me/saved-opportunities")
class SavedController {
    private final SavedService service;
    SavedController(SavedService service) { this.service = service; }

    @GetMapping
    SavedService.SavedPage list(@AuthenticationPrincipal User actor,
            @RequestParam(required=false) UUID opportunityId, @RequestParam(defaultValue="20") int limit,
            @RequestParam(defaultValue="ALL") SavedService.Availability availability,
            @RequestParam(required=false) Type type,
            @RequestParam(required=false) String cursor) {
        return service.list(actor.id(), opportunityId, availability, type, limit, cursor);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@AuthenticationPrincipal User actor, @PathVariable UUID id) { service.save(actor.id(), id); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal User actor, @PathVariable UUID id) { service.remove(actor.id(), id); }
}
