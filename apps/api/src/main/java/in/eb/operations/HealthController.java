package in.eb.operations;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
class HealthController {
    record Status(String status) {}
    private final HealthService health;
    HealthController(HealthService health) { this.health = health; }

    @GetMapping("/live")
    ResponseEntity<Status> live() { return response(health.live()); }

    @GetMapping("/ready")
    ResponseEntity<Status> ready() { return response(health.ready()); }

    private ResponseEntity<Status> response(boolean up) {
        return ResponseEntity.status(up ? 200 : 503).cacheControl(CacheControl.noStore())
                .body(new Status(up ? "UP" : "DOWN"));
    }
}
