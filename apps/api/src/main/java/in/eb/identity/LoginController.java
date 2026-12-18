package in.eb.identity;

import static in.eb.identity.SessionStore.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class LoginController {
    record Bootstrap(String csrfToken, User user, String deliveryMode) {}
    record Phone(@NotNull @Pattern(regexp = "\\+[1-9][0-9]{7,14}") String phone) {}
    record Proof(@NotNull UUID challengeId, @NotNull @Pattern(regexp = "[0-9]{6}") String code) {}
    private final LoginService login;
    private final SessionStore sessions;

    LoginController(LoginService login, SessionStore sessions) {
        this.login = login;
        this.sessions = sessions;
    }

    @GetMapping("/session")
    ResponseEntity<Bootstrap> session(@RequestAttribute(value = ATTRIBUTE, required = false) Session current) {
        if (current == null) return issued(sessions.create(null));
        return ResponseEntity.ok(new Bootstrap(current.csrf(), current.user(), login.deliveryMode()));
    }

    @PostMapping("/auth/otp/challenges")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LoginService.ChallengeReceipt challenge(@RequestAttribute(ATTRIBUTE) Session current, @Valid @RequestBody Phone phone) {
        return login.request(current, phone.phone());
    }

    @PostMapping("/auth/otp/verify")
    ResponseEntity<Bootstrap> verify(@RequestAttribute(ATTRIBUTE) Session current, @Valid @RequestBody Proof proof) {
        return issued(login.verify(current, proof.challengeId(), proof.code()));
    }

    private ResponseEntity<Bootstrap> issued(Issued issued) {
        Session session = issued.session();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, issued.cookie().toString())
                .body(new Bootstrap(session.csrf(), session.user(), login.deliveryMode()));
    }

    @DeleteMapping("/session")
    ResponseEntity<Void> logout(@RequestAttribute(ATTRIBUTE) Session current) {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessions.revoke(current).toString()).build();
    }
}

@RestController
@Profile("local")
class LocalInboxController {
    record Request(@NotNull UUID challengeId) {}
    record Delivery(String code) {}
    private final LoginService login;
    private final LocalInbox inbox;

    LocalInboxController(LoginService login, LocalInbox inbox) {
        this.login = login;
        this.inbox = inbox;
    }

    @PostMapping("/api/v1/local/inbox")
    Delivery read(@RequestAttribute(ATTRIBUTE) Session current, @Valid @RequestBody Request input) {
        return new Delivery(login.localCode(current, input.challengeId(), inbox));
    }
}
