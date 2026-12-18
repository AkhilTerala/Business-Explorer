package in.eb.applications;

import in.eb.identity.SessionStore.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/applications/{id}")
class ContactController {
    private final ContactService service;
    ContactController(ContactService service) { this.service = service; }

    record Grant(@NotNull @AssertTrue Boolean granted, @NotBlank @Size(max=64) String noticeVersion) {}

    @GetMapping("/contact-consent")
    ResponseEntity<ContactService.Consent> read(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        return response(service.read(user.id(),id));
    }

    @PutMapping("/contact-consent")
    ResponseEntity<ContactService.Consent> allow(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Grant input) {
        return response(service.update(user.id(),id,tag,true,input.noticeVersion()));
    }

    @DeleteMapping("/contact-consent")
    ResponseEntity<Void> revoke(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag) {
        var result = service.update(user.id(),id,tag,false,null);
        return ResponseEntity.noContent().eTag(result.tag()).build();
    }

    @GetMapping("/contact")
    ContactService.Disclosure reveal(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        return service.reveal(user.id(),id);
    }

    private ResponseEntity<ContactService.Consent> response(ContactService.Versioned result) {
        return ResponseEntity.ok().eTag(result.tag()).body(result.value());
    }
}
