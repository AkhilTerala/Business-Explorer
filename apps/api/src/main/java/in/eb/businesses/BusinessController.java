package in.eb.businesses;

import in.eb.Pages.Page;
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
class BusinessController {
    private final BusinessService service;
    BusinessController(BusinessService service) { this.service = service; }

    @PostMapping("/businesses")
    ResponseEntity<Business> create(@AuthenticationPrincipal User user, @Valid @RequestBody BusinessFields profile) {
        var result = service.register(user.id(), profile);
        return ResponseEntity.created(URI.create("/api/v1/businesses/" + result.id() + "/management"))
                .eTag(result.etag()).body(result);
    }

    @GetMapping("/me/businesses")
    Page<Business> list(@AuthenticationPrincipal User user, @RequestParam(defaultValue = "20") int limit,
                        @RequestParam(required = false) String cursor) {
        return service.list(user.id(), limit, cursor);
    }

    @GetMapping("/businesses/{id}/management")
    ResponseEntity<Business> detail(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        var result = service.read(id, user.id());
        return ResponseEntity.ok().eTag(result.etag()).body(result);
    }

    @PatchMapping("/businesses/{id}/management")
    ResponseEntity<Business> update(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag, @Valid @RequestBody BusinessFields patch) {
        var result = service.edit(id, user.id(), tag, patch);
        return ResponseEntity.ok().eTag(result.etag()).body(result);
    }

    @GetMapping("/admin/businesses/{id}")
    ResponseEntity<Business> inspect(@AuthenticationPrincipal User user, @PathVariable UUID id) {
        var item=service.inspect(id,user.id());
        return ResponseEntity.ok().eTag(item.etag()).body(item);
    }

    record Suspension(@NotBlank @Size(max=500) @Pattern(regexp="[^\\p{Cc}&&[^\\n\\r]]*") String reason) {}

    @PostMapping("/admin/businesses/{id}/suspend")
    ResponseEntity<Business> suspend(@AuthenticationPrincipal User user, @PathVariable UUID id,
            @RequestHeader(value="If-Match",required=false) String tag, @Valid @RequestBody Suspension body) {
        var item=service.suspend(id,user.id(),tag,body.reason(),UUID.randomUUID());
        return ResponseEntity.ok().eTag(item.etag()).body(item);
    }
}
