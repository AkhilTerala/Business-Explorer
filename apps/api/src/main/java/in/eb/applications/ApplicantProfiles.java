package in.eb.applications;

import in.eb.ApiProblem;
import in.eb.Versions;
import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ApplicantProfiles {
    record Profile(Application.Candidate candidate, String tag) {}

    // Older private profiles can contain contact text. Never copy it into the shared snapshot.
    private static final Pattern CONTACT = Pattern.compile("(?iu)@|https?://|www\\.|(?:\\p{Nd}[^\\p{L}\\p{Nd}]*){7}");
    private final JdbcTemplate db;
    ApplicantProfiles(JdbcTemplate db) { this.db = db; }

    Profile read(UUID account, boolean lock) {
        return db.query("""
            SELECT display_name,skills,version FROM account a JOIN seeker_profile s ON a.id=s.account_id
            WHERE a.id=? AND a.status='ACTIVE'
            """ + (lock ? " FOR SHARE OF a,s" : ""), (r,n) -> {
            String name = r.getString("display_name");
            var skills = Arrays.stream((String[]) r.getArray("skills").getArray())
                    .filter(value -> !CONTACT.matcher(value).find()).toList();
            var candidate = new Application.Candidate(name != null && CONTACT.matcher(name).find() ? null : name, skills);
            return new Profile(candidate, Versions.tag(account, r.getLong("version")));
        },account).stream().findFirst().orElseThrow(() -> new ApiProblem(401,"SESSION_REQUIRED"));
    }
}
