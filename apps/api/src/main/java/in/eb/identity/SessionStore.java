package in.eb.identity;

import in.eb.ApiProblem;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SessionStore {
    static final String ATTRIBUTE = "in.eb.session";
    public record User(UUID id, String displayName, String language, List<String> roles) {}
    record Session(byte[] digest, String csrf, User user) {}
    record Issued(Session session, ResponseCookie cookie) {}

    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    private final boolean local;

    SessionStore(JdbcTemplate jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.local = environment.matchesProfiles("local");
        if (local && environment.getActiveProfiles().length != 1)
            throw new IllegalStateException("The synthetic local profile must run alone");
    }

    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String cookieName() { return local ? "EB_LOCAL" : "__Host-EB"; }

    private ResponseCookie cookie(String value, Duration duration) {
        return ResponseCookie.from(cookieName(), value).httpOnly(true).secure(!local)
                .sameSite("Lax").path("/").maxAge(duration).build();
    }

    Issued create(UUID account) {
        String value = token();
        Duration ttl = account == null ? Duration.ofMinutes(30) : Duration.ofHours(12);
        byte[] hash = digest(value);
        jdbc.update("""
            INSERT INTO web_session(id_digest,csrf_token,account_id,expires_at)
            VALUES (?,?,?,statement_timestamp() + ? * interval '1 second')
            """, hash, token(), account, ttl.toSeconds());
        Session session = find(hash);
        if (session == null) throw new ApiProblem(403, "FORBIDDEN");
        return new Issued(session, cookie(value, ttl));
    }

    Session resolve(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (cookieName().equals(cookie.getName()) && cookie.getValue().matches("[\\w-]{43}"))
                return find(digest(cookie.getValue()));
        }
        return null;
    }

    private Session find(byte[] hash) {
        return jdbc.query("""
            SELECT s.csrf_token, s.account_id, a.display_name, a.preferred_language,
                ARRAY(SELECT role FROM account_role WHERE account_id = a.id ORDER BY role) roles
            FROM web_session s LEFT JOIN account a ON a.id=s.account_id
            WHERE s.id_digest=? AND s.revoked_at IS NULL AND s.expires_at > statement_timestamp()
              AND (s.account_id IS NULL OR a.status='ACTIVE')
            """, (rs, n) -> {
                UUID id = rs.getObject("account_id", UUID.class);
                var user = id == null ? null : new User(id, rs.getString("display_name"),
                    rs.getString("preferred_language"), Arrays.asList((String[]) rs.getArray("roles").getArray()));
                return new Session(hash, rs.getString("csrf_token"), user);
            }, hash).stream().findFirst().orElse(null);
    }

    void lockGuest(Session session) {
        if (session == null || session.user() != null || jdbc.query("""
            SELECT 1 FROM web_session WHERE id_digest=? AND account_id IS NULL
            AND revoked_at IS NULL AND expires_at>statement_timestamp() FOR UPDATE
            """, (rs, n) -> 1, session.digest()).isEmpty()) {
            throw new ApiProblem(403, "FORBIDDEN");
        }
    }

    ResponseCookie revoke(Session session) {
        jdbc.update("UPDATE web_session SET revoked_at=now() WHERE id_digest=?", session.digest());
        return cookie("", Duration.ZERO);
    }
}
