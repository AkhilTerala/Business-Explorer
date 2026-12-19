package in.eb.identity;

import in.eb.ApiProblem;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static in.eb.identity.SessionStore.*;

@Service
class LoginService {
    record ChallengeReceipt(UUID challengeId, Instant expiresAt) {}
    private final IdentityKeys keys;
    private final SessionStore sessions;
    private final ChallengeRepository challenges;
    private final Optional<OtpDelivery> delivery;

    LoginService(IdentityKeys keys, SessionStore sessions, ChallengeRepository challenges, Optional<OtpDelivery> delivery) {
        this.keys = keys;
        this.sessions = sessions;
        this.challenges = challenges;
        this.delivery = delivery;
    }

    String deliveryMode() {
        return delivery.map(d -> d instanceof LocalInbox ? "LOCAL" : "SMS").orElse("UNAVAILABLE");
    }

    @Transactional
    ChallengeReceipt request(Session session, String phone) {
        var provider = delivery.orElseThrow(() -> new ApiProblem(503, "DELIVERY_UNAVAILABLE"));
        sessions.lockGuest(session);
        byte[] digest = keys.phoneDigest(phone);
        if (challenges.throttled(digest, session.digest())) throw new Rejected(true);
        UUID id = UUID.randomUUID();
        String code = keys.newCode();
        Instant expiry = challenges.insert(id, session.digest(), digest, keys.encrypt(phone, digest), keys.verifier(id, code));
        provider.send(id, phone, code, expiry);
        return new ChallengeReceipt(id, expiry);
    }

    private static class Rejected extends ApiProblem {
        Rejected(boolean limited) {
            super(limited ? 429 : 422, limited ? "RATE_LIMITED" : "INVALID_CODE", null, limited ? 600 : 0);
        }
    }

    // Failed attempts are durable. Infrastructure errors still roll back the entire operation.
    @Transactional(noRollbackFor = Rejected.class)
    Issued verify(Session session, UUID id, String code) {
        sessions.lockGuest(session);
        var challenge = challenges.find(id, session.digest());
        if (challenge == null) throw new Rejected(false);
        if (challenges.tooManyFailures(challenge.phone())) throw new Rejected(true);
        if (!MessageDigest.isEqual(keys.verifier(id, code), challenge.verifier())) {
            challenges.failed(challenge);
            throw new Rejected(challenge.attempts() == 4);
        }
        challenges.finish(id);
        UUID account = challenges.resolveAccount(challenge.phone(), challenge.encryptedPhone());
        if (!challenges.maySignIn(account,id)) throw new Rejected(false);
        sessions.revoke(session);
        return sessions.create(account);
    }

    @Transactional
    String localCode(Session session, UUID id, LocalInbox inbox) {
        sessions.lockGuest(session);
        if (challenges.find(id, session.digest()) == null) throw new ApiProblem(404, "UNAVAILABLE");
        return inbox.read(id);
    }
}
