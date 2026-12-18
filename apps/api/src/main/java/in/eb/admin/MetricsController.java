package in.eb.admin;

import in.eb.ListingTypes.Type;
import in.eb.identity.SessionStore.User;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
class MetricsController {
    private final MetricsService service;
    MetricsController(MetricsService service) { this.service = service; }

    @GetMapping("/metrics")
    MetricsService.Snapshot metrics(@AuthenticationPrincipal User user,
            @RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(required=false) UUID localityId, @RequestParam(required=false) Type type) {
        return service.snapshot(user.id(),from,to,localityId,type);
    }
}
