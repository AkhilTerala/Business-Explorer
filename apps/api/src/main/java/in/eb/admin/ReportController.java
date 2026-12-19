package in.eb.admin;

import in.eb.Pages.Page;
import in.eb.Versions;
import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static in.eb.admin.Report.*;

@RestController
@RequestMapping("/api/v1")
class ReportController {
    private final ReportService service;
    ReportController(ReportService service) { this.service=service; }

    @PostMapping("/reports")
    ResponseEntity<Receipt> submit(@AuthenticationPrincipal User actor, @Valid @RequestBody Complaint input) {
        var receipt=service.submit(actor.id(),input);
        return ResponseEntity.created(URI.create("/api/v1/me/reports")).body(receipt);
    }

    @GetMapping("/me/reports")
    Page<Receipt> mine(@AuthenticationPrincipal User actor, @RequestParam(defaultValue="20") int limit,
                       @RequestParam(required=false) String cursor) {
        return service.mine(actor.id(),limit,cursor);
    }

    @GetMapping("/admin/reports")
    Page<Receipt> queue(@AuthenticationPrincipal User actor, @RequestParam(defaultValue="OPEN") Status status,
            @RequestParam(required=false) UUID targetId, @RequestParam(defaultValue="20") int limit,
            @RequestParam(required=false) String cursor) {
        return service.queue(actor.id(),status,targetId,limit,cursor);
    }

    @GetMapping("/admin/reports/{id}")
    ResponseEntity<Case> detail(@AuthenticationPrincipal User actor, @PathVariable UUID id) {
        return response(service.detail(actor.id(),id));
    }

    @PostMapping("/admin/reports/{id}/resolve")
    ResponseEntity<Case> resolve(@AuthenticationPrincipal User actor, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Decision input) {
        return response(service.resolve(actor.id(),id,tag,input));
    }

    private ResponseEntity<Case> response(Case item) {
        return ResponseEntity.ok().eTag(Versions.tag(item.report().id(),item.version())).body(item);
    }
}
