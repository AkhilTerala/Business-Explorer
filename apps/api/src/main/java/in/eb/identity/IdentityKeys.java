package in.eb.identity;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
final class IdentityKeys {
    private final SecureRandom random = new SecureRandom();
    private final byte[] lookupKey;
    private final byte[] verificationKey;
    private final SecretKeySpec encryptionKey;

    IdentityKeys(@Value("${EB_IDENTITY_KEY}") String encoded) {
        byte[] root = Base64.getDecoder().decode(encoded);
        if (root.length != 32) throw new IllegalArgumentException("EB_IDENTITY_KEY must be 32 random bytes in Base64");
        lookupKey = mac(root, "eb/phone/v1");
        verificationKey = mac(root, "eb/otp/v1");
        encryptionKey = new SecretKeySpec(mac(root, "eb/contact/v1"), "AES");
    }

    private static byte[] mac(byte[] key, String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    byte[] phoneDigest(String phone) { return mac(lookupKey, phone); }
    byte[] verifier(UUID challenge, String code) { return mac(verificationKey, challenge + ":" + code); }
    String newCode() { return String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000)); }

    byte[] encrypt(String phone, byte[] digest) {
        try {
            byte[] nonce = new byte[12];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(128, nonce));
            cipher.updateAAD(digest);
            byte[] encrypted = cipher.doFinal(phone.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    String decrypt(byte[] sealed, byte[] digest) {
        if (sealed.length < 28) throw new IllegalStateException("Invalid contact");
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(128, sealed, 0, 12));
            cipher.updateAAD(digest);
            return new String(cipher.doFinal(sealed, 12, sealed.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Invalid contact", e);
        }
    }
}
