package in.eb.identity;

import java.time.Instant;
import java.util.UUID;

/** Connect a reviewed provider here before enabling delivery outside local development. */
interface OtpDelivery {
    void send(UUID challengeId, String destination, String code, Instant expiresAt);
}
