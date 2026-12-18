package in.eb.discovery;

import in.eb.ApiProblem;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
class Cursor {
    record Position(Instant time, UUID id) {}
    private final byte[] key = new byte[32];

    Cursor() {
        new SecureRandom().nextBytes(key);
    }

    private byte[] sign(byte[] payload, String filters) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            mac.update(payload);
            return mac.doFinal(filters.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    String encode(Position p, String filters) {
        byte[] payload = ByteBuffer.allocate(28)
                .putLong(p.time.getEpochSecond()).putInt(p.time.getNano())
                .putLong(p.id.getMostSignificantBits()).putLong(p.id.getLeastSignificantBits()).array();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                ByteBuffer.allocate(60).put(payload).put(sign(payload, filters)).array());
    }

    Position decode(String token, String filters) {
        if (token == null) return null;
        if (!token.matches("[A-Za-z0-9_-]{80}")) throw new ApiProblem(400, "INVALID_CURSOR");
        var data = ByteBuffer.wrap(Base64.getUrlDecoder().decode(token));
        byte[] payload = new byte[28], signature = new byte[32];
        data.get(payload).get(signature);
        if (!MessageDigest.isEqual(signature, sign(payload, filters))) throw new ApiProblem(400, "INVALID_CURSOR");
        var p = ByteBuffer.wrap(payload);
        return new Position(Instant.ofEpochSecond(p.getLong(), p.getInt()), new UUID(p.getLong(), p.getLong()));
    }
}
