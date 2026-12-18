package in.eb.opportunities;

import in.eb.ApiProblem;
import java.util.regex.Pattern;
import static in.eb.opportunities.ManagedListing.*;

final class PublishingRules {
    private PublishingRules() {}

    // Screen obvious contact sharing and prohibited claims. Every submission still needs human review.
    private static final Pattern UNSAFE = Pattern.compile(
            "(?iu)@|https?://|www\\.|(?:\\p{Nd}[ .()+-]*){7}|guaranteed\\s+(?:returns?|profits?)|"
            + "(?:pay|required|mandatory)\\s+(?:a\\s+)?(?:candidate\\s+)?deposit|హామీతో లాభాలు");

    private static void text(String value) {
        if (value == null || value.isBlank()) throw new ApiProblem(422, "INCOMPLETE_TERMS");
        if (UNSAFE.matcher(value).find()) throw new ApiProblem(422, "UNSAFE_TERMS");
    }

    static void validate(ManagedListing item) {
        if (!"VERIFIED".equals(item.businessStatus())) throw new ApiProblem(409, "VERIFICATION_REQUIRED");
        text(item.title());
        text(item.description());
        switch (item.details()) {
            case Job j -> {
                if (j.pay() == null || j.payPeriod() == null || j.employmentType() == null
                        || j.skills() == null || j.skills().isEmpty()) throw new ApiProblem(422, "INCOMPLETE_TERMS");
                text(j.workHours());
                j.skills().forEach(PublishingRules::text);
            }
            case Partner p -> {
                if (p.capital() == null) throw new ApiProblem(422, "INCOMPLETE_TERMS");
                text(p.role());
                text(p.ownershipTerms());
                text(p.profitTerms());
            }
            case Franchise f -> {
                if (f.investment() == null || f.authorizationEvidenceId() == null)
                    throw new ApiProblem(422, "INCOMPLETE_TERMS");
                text(f.authorizationSummary());
            }
        }
    }
}
