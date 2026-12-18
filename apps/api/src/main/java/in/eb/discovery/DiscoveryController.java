package in.eb.discovery;

import static in.eb.discovery.Views.*;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class DiscoveryController {
    private final DiscoveryService service;

    DiscoveryController(DiscoveryService service) {
        this.service = service;
    }

    @GetMapping("/opportunities")
    Page<Listing> search(@Valid @ModelAttribute DiscoveryQuery query) {
        return service.search(query);
    }

    @GetMapping("/opportunities/{id}")
    Listing detail(@PathVariable UUID id) {
        return service.detail(id);
    }

    @GetMapping("/businesses/{id}")
    Profile profile(@PathVariable UUID id) {
        return service.profile(id);
    }

    @GetMapping("/localities")
    Page<Locality> localities() {
        return service.localities();
    }
}
