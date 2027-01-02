package in.eb.applications;

import in.eb.Pages.Page;
import in.eb.ListingTypes.Type;
import static in.eb.applications.Application.*;
import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class ApplicationController {
    private final ApplicationService service;
    ApplicationController(ApplicationService service) { this.service = service; }

    record Submission() {}
    record Change(@NotNull Status to) {}

    @GetMapping("/opportunities/{id}/application-preview")
    ResponseEntity<Preview> preview(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        var review = service.preview(user.id(),id);
        return ResponseEntity.ok().eTag(review.tag()).body(review.preview());
    }

    @PostMapping("/opportunities/{id}/applications")
    ResponseEntity<Application> submit(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @RequestBody Submission input) {
        var result = service.apply(user.id(),id,tag);
        return ResponseEntity.created(URI.create("/api/v1/applications/" + result.id())).eTag(result.tag()).body(result);
    }

    @GetMapping("/me/applications")
    TrackingPage mine(@AuthenticationPrincipal User user, @RequestParam(required=false) Status status,
            @RequestParam(required=false) Type type, @RequestParam(defaultValue="") String q,
            @RequestParam(defaultValue="20") int limit, @RequestParam(required=false) String cursor) {
        return service.list(user.id(),null,status,type,q,limit,cursor);
    }

    @GetMapping("/opportunities/{id}/applications")
    TrackingPage queue(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestParam(required=false) Status status, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) Type type, @RequestParam(defaultValue="") String q,
            @RequestParam(required=false) String cursor) {
        return service.list(user.id(),id,status,type,q,limit,cursor);
    }

    @GetMapping("/applications/{id}")
    ResponseEntity<Detail> detail(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        return response(service.detail(user.id(),id));
    }

    @PostMapping("/applications/{id}/status-changes")
    ResponseEntity<Detail> change(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Change input) {
        return response(service.change(user.id(),id,tag,input.to()));
    }

    private ResponseEntity<Detail> response(Detail result) {
        return ResponseEntity.ok().eTag(result.application().tag()).body(result);
    }

    record Affirmation(@NotNull @AssertTrue Boolean confirmed) {}

    @PutMapping("/applications/{id}/outcome-confirmations/me")
    Outcome confirm(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @Valid @RequestBody Affirmation input) {
        return service.confirm(user.id(),id);
    }

    @GetMapping("/me/notifications")
    Page<Update> updates(@AuthenticationPrincipal User user, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) String cursor, @RequestParam(defaultValue="false") boolean unread) {
        return service.updates(user.id(),limit,cursor,unread);
    }

    record UpdateSummary(long unread) {}

    @GetMapping("/me/notifications/summary")
    UpdateSummary updateSummary(@AuthenticationPrincipal User user) {
        return new UpdateSummary(service.unreadUpdates(user.id()));
    }

    @PutMapping("/me/notifications/read")
    UpdateSummary readAllUpdates(@AuthenticationPrincipal User user) {
        return new UpdateSummary(service.readAllUpdates(user.id()));
    }

    @PutMapping("/me/notifications/{id}/read")
    Update markRead(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        return service.markRead(user.id(),id);
    }
}
