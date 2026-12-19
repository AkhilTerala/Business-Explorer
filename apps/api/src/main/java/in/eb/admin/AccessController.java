package in.eb.admin;

import in.eb.Pages.Page;
import in.eb.Versions;
import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static in.eb.admin.AccessRepository.*;

@RestController
@RequestMapping("/api/v1/admin")
class AccessController {
    record Change(@NotNull Status status, @NotNull Reason reason) {}
    private final AccessService access;
    AccessController(AccessService access) { this.access=access; }

    @GetMapping("/accounts")
    Page<Entry> accounts(@AuthenticationPrincipal User user, @RequestParam(defaultValue="ACTIVE") Status status,
            @RequestParam(required=false) UUID accountId, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) String cursor) {
        return access.accounts(user.id(),status,accountId,limit,cursor);
    }

    @GetMapping("/accounts/{id}")
    ResponseEntity<Entry> detail(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        return response(access.detail(user.id(),id));
    }

    @PostMapping("/accounts/{id}/status-changes")
    ResponseEntity<Entry> change(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Change input) {
        return response(access.change(user.id(),id,tag,input.status(),input.reason()));
    }

    @GetMapping("/audit-events")
    Page<Event> history(@AuthenticationPrincipal User user, @RequestParam(required=false) UUID requestId,
            @RequestParam(required=false) UUID subjectId, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) String cursor) {
        return access.history(user.id(),requestId,subjectId,limit,cursor);
    }

    private ResponseEntity<Entry> response(Entry item) {
        return ResponseEntity.ok().eTag(Versions.tag(item.id(),item.version())).body(item);
    }
}
