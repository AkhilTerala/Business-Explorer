package in.eb.identity;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
class LocalReviewer implements ApplicationRunner {
    private final IdentityKeys keys;
    private final ChallengeRepository accounts;
    private final JdbcTemplate db;

    LocalReviewer(IdentityKeys keys, ChallengeRepository accounts, JdbcTemplate db) {
        this.keys = keys;
        this.accounts = accounts;
        this.db = db;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String phone = "+12025550198";
        byte[] digest = keys.phoneDigest(phone);
        var id = accounts.resolveAccount(digest, keys.encrypt(phone, digest));
        if (db.update("INSERT INTO account_role VALUES (?, 'ADMIN') ON CONFLICT DO NOTHING", id) == 1) {
            db.update("INSERT INTO audit_event(action,subject_type,subject_id) VALUES ('LOCAL_REVIEWER_GRANTED','ACCOUNT',?)", id);
        }
    }
}
