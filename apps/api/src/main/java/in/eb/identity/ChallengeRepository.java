package in.eb.identity;

import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class ChallengeRepository {
    record Challenge(UUID id, byte[] phone, byte[] encryptedPhone, byte[] verifier, int attempts) {}
    private final JdbcTemplate jdbc;
    ChallengeRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    // Serialize challenge issuance across browsers for this phone, including the first request.
    private void lockPhone(byte[] digest) {
        jdbc.query("SELECT pg_advisory_xact_lock(?)", rs -> {}, java.nio.ByteBuffer.wrap(digest).getLong());
    }

    boolean tooManyFailures(byte[] digest) {
        lockPhone(digest);
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT coalesce(sum(attempts),0) >= 10 FROM otp_challenge
            WHERE phone_digest=? AND created_at > statement_timestamp() - interval '10 minutes'
            """, Boolean.class, digest));
    }

    boolean throttled(byte[] digest, byte[] session) {
        lockPhone(digest);
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT count(*) FILTER (WHERE phone_digest=?) >= 3
                OR count(*) FILTER (WHERE session_digest=?) >= 6
                OR coalesce(sum(attempts) FILTER (WHERE phone_digest=?),0) >= 10
            FROM otp_challenge WHERE created_at > statement_timestamp() - interval '10 minutes'
            AND (phone_digest=? OR session_digest=?)
            """, Boolean.class, digest, session, digest, digest, session));
    }

    Instant insert(UUID id, byte[] session, byte[] digest, byte[] encrypted, byte[] verifier) {
        jdbc.update("""
            UPDATE otp_challenge SET consumed_at=now(), encrypted_phone=NULL, verifier=NULL
            WHERE session_digest=? AND consumed_at IS NULL
            """, session);
        return jdbc.queryForObject("""
            INSERT INTO otp_challenge(id,session_digest,phone_digest,encrypted_phone,verifier,expires_at)
            VALUES (?,?,?,?,?,statement_timestamp() + interval '5 minutes') RETURNING expires_at
            """, (rs, n) -> rs.getTimestamp(1).toInstant(), id, session, digest, encrypted, verifier);
    }

    Challenge find(UUID id, byte[] session) {
        return jdbc.query("""
            SELECT phone_digest, encrypted_phone, verifier, attempts FROM otp_challenge
            WHERE id=? AND session_digest=? AND consumed_at IS NULL AND expires_at>statement_timestamp()
            FOR UPDATE
            """, (rs, n) -> new Challenge(id, rs.getBytes(1), rs.getBytes(2), rs.getBytes(3), rs.getInt(4)),
            id, session).stream().findFirst().orElse(null);
    }

    void finish(UUID id) {
        jdbc.update("UPDATE otp_challenge SET consumed_at=now(), encrypted_phone=NULL, verifier=NULL WHERE id=?", id);
    }

    void failed(Challenge challenge) {
        jdbc.update("UPDATE otp_challenge SET attempts=attempts+1 WHERE id=?", challenge.id());
        if (challenge.attempts() + 1 >= 5) finish(challenge.id());
    }

    UUID resolveAccount(byte[] digest, byte[] encrypted) {
        lockPhone(digest);
        var existing = jdbc.query("""
            SELECT account_id FROM account_contact WHERE phone_digest=?
            """, (rs, n) -> rs.getObject(1, UUID.class), digest);
        if (!existing.isEmpty()) return existing.getFirst();
        UUID account = UUID.randomUUID();
        jdbc.update("INSERT INTO account(id) VALUES (?)", account);
        jdbc.update("INSERT INTO account_role(account_id,role) VALUES (?,'SEEKER')", account);
        jdbc.update("INSERT INTO seeker_profile(account_id) VALUES (?)", account);
        jdbc.update("INSERT INTO account_contact(account_id,phone_digest,encrypted_phone) VALUES (?,?,?)",
                account, digest, encrypted);
        return account;
    }

    // Hold the account lock through session creation. Restoring access requires a fresh challenge.
    boolean maySignIn(UUID account, UUID challenge) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT a.status='ACTIVE' AND (a.access_changed_at IS NULL OR c.created_at>a.access_changed_at)
            FROM account a CROSS JOIN otp_challenge c WHERE a.id=? AND c.id=? FOR SHARE OF a
            """,Boolean.class,account,challenge));
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void purge() {
        jdbc.update("""
            UPDATE otp_challenge SET consumed_at=now(), encrypted_phone=NULL, verifier=NULL
            WHERE consumed_at IS NULL AND expires_at <= statement_timestamp()
            """);
        jdbc.update("DELETE FROM otp_challenge WHERE expires_at < now() - interval '10 minutes'");
        jdbc.update("""
            DELETE FROM web_session s WHERE (expires_at<=now() OR revoked_at IS NOT NULL)
            AND NOT EXISTS (SELECT 1 FROM otp_challenge c WHERE c.session_digest=s.id_digest)
            """);
    }
}
