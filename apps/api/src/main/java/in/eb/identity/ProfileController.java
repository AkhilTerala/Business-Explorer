package in.eb.identity;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me")
class ProfileController {
    private final ProfileService profiles;
    ProfileController(ProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    ResponseEntity<ProfileService.Profile> read(@AuthenticationPrincipal SessionStore.User user) {
        return response(profiles.read(user.id()));
    }

    @PatchMapping
    ResponseEntity<ProfileService.Profile> update(@AuthenticationPrincipal SessionStore.User user,
            @RequestHeader(value = "If-Match", required = false) String etag, @Valid @RequestBody ProfilePatch patch) {
        return response(profiles.update(user.id(), etag, patch));
    }

    private ResponseEntity<ProfileService.Profile> response(ProfileService.Versioned result) {
        return ResponseEntity.ok().eTag(result.etag()).body(result.profile());
    }
}
