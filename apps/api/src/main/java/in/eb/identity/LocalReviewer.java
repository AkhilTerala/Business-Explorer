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
        var id = demoAccount("98");
        if (db.update("INSERT INTO account_role VALUES (?, 'ADMIN') ON CONFLICT DO NOTHING", id) == 1) {
            db.update("INSERT INTO audit_event(action,subject_type,subject_id) VALUES ('LOCAL_REVIEWER_GRANTED','ACCOUNT',?)", id);
        }

        // Only the original synthetic fixtures lack authors and publication records.
        var owner = demoAccount("97");
        db.update("INSERT INTO account_role VALUES (?, 'OWNER') ON CONFLICT DO NOTHING", owner);
        db.update("""
            INSERT INTO business_owner(business_id,account_id)
            SELECT DISTINCT o.business_id,?::uuid FROM opportunity o JOIN business b ON b.id=o.business_id
            WHERE o.created_by IS NULL AND b.sample AND o.id::text LIKE '30000000-0000-4000-8000-0000000000%'
            ON CONFLICT DO NOTHING
            """,owner);
        db.update("""
            INSERT INTO listing_review(business_id,opportunity_id,submitted_by,submitted_version,submitted_at,
                                       reviewer_id,decision,reason,decided_at,public_terms)
            SELECT p.business_id,p.id,?,0,p.published_at,?,'PUBLISH','Fictional sample',p.published_at,
                   to_jsonb(p)-'search_document'
            FROM public_listing p JOIN opportunity o ON o.id=p.id
            WHERE p.sample AND o.created_by IS NULL AND p.id::text LIKE '30000000-0000-4000-8000-0000000000%'
            ON CONFLICT DO NOTHING
            """,owner,id);
    }

    private java.util.UUID demoAccount(String suffix) {
        String phone = "+120255501" + suffix;
        byte[] digest = keys.phoneDigest(phone);
        return accounts.resolveAccount(digest, keys.encrypt(phone, digest));
    }
}
