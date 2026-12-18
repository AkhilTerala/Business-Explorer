package in.eb.identity;

import in.eb.ApiProblem;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProfileService {
    record Profile(UUID id, String displayName, String language, UUID localityId, String[] skills,
                   String[] interests, String experience, Long investmentBudgetPaise, long version) {}
    record Versioned(Profile profile, String etag) {}

    private final AccountRepository accounts;
    ProfileService(AccountRepository accounts) { this.accounts = accounts; }

    private Account active(UUID id) {
        return accounts.findByIdAndStatus(id, "ACTIVE").orElseThrow(() -> new ApiProblem(401, "SESSION_REQUIRED"));
    }

    private Versioned view(Account a) {
        var profile = new Profile(a.id, a.displayName, a.preferredLanguage, a.localityId, a.skills, a.interests,
                a.experience, a.investmentBudgetPaise, a.version);
        return new Versioned(profile, a.etag());
    }

    @Transactional(readOnly = true)
    Versioned read(UUID id) {
        return view(active(id));
    }

    private static String[] tags(List<String> values) {
        return values.stream().map(String::strip).distinct().toArray(String[]::new);
    }

    @Transactional
    Versioned update(UUID id, String etag, ProfilePatch patch) {
        if (etag == null) throw new ApiProblem(428, "VERSION_REQUIRED");
        var account = active(id);
        if (!account.etag().equals(etag)) throw new ApiProblem(412, "STALE_PROFILE");
        if (patch.displayName != null) {
            if (patch.displayName.isBlank()) throw ApiProblem.invalid("displayName");
            account.displayName = patch.displayName.strip();
        }
        if (patch.localityProvided) {
            if (patch.localityId != null && !accounts.enabledLocality(patch.localityId))
                throw ApiProblem.invalid("localityId");
            account.localityId = patch.localityId;
        }
        if (patch.language != null) account.preferredLanguage = patch.language;
        if (patch.skills != null) account.skills = tags(patch.skills);
        if (patch.interests != null) account.interests = tags(patch.interests);
        if (patch.experience != null) account.experience = patch.experience.strip();
        if (patch.budgetProvided) account.investmentBudgetPaise = patch.investmentBudgetPaise;
        account.updatedAt = Instant.now();
        accounts.flush();
        return view(account);
    }
}
