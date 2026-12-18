package in.eb.identity;

import in.eb.ApiProblem;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Called only after the application service has checked and locked participant access. */
@Service
public class VerifiedPhone {
    private final JdbcTemplate db;
    private final IdentityKeys keys;
    VerifiedPhone(JdbcTemplate db, IdentityKeys keys) { this.db = db; this.keys = keys; }

    @Transactional(propagation = Propagation.MANDATORY)
    public String read(UUID account) {
        return db.query("""
            SELECT phone_digest,encrypted_phone FROM account_contact c JOIN account a ON a.id=c.account_id
            WHERE a.id=? AND a.status='ACTIVE' AND c.key_version=1 FOR SHARE OF c,a
            """,(r,n) -> keys.decrypt(r.getBytes(2),r.getBytes(1)),account)
                .stream().findFirst().orElseThrow(() -> new ApiProblem(403,"CONTACT_UNAVAILABLE"));
    }
}
