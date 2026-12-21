package in.eb.discovery;

import in.eb.ListingTypes.*;
import in.eb.ApiProblem;

import static in.eb.discovery.Views.*;
import jakarta.validation.constraints.*;
import java.text.Normalizer;
import java.util.List;
import java.util.UUID;

record DiscoveryQuery(@Size(max = 12) List<@NotNull UUID> localityId, Type type, UUID businessId,
                      @Size(max = 100) @Pattern(regexp = "[^\\p{Cc}]*") String q, Sort sort,
                      @Pattern(regexp = "en|te") String contentLanguage,
                      Employment employmentType, Period payPeriod,
                      @PositiveOrZero @Max(MAX_AMOUNT) Long minPayPaise,
                      @PositiveOrZero @Max(MAX_AMOUNT) Long maxPayPaise,
                      @PositiveOrZero @Max(MAX_AMOUNT) Long minInvestmentPaise,
                      @PositiveOrZero @Max(MAX_AMOUNT) Long maxInvestmentPaise,
                      @Min(1) @Max(50) Integer limit, String cursor) {
    static final long MAX_AMOUNT = 9007199254740991L;

    enum Sort { NEWEST, RELEVANCE }

    DiscoveryQuery {
        if (localityId == null) localityId = List.of();
        q = q == null ? "" : Normalizer.normalize(q.strip(), Normalizer.Form.NFC);
        if (sort == null) sort = Sort.NEWEST;
        if (limit == null) limit = 20;
    }

    void validateTerms() {
        if (localityId.stream().distinct().count() != localityId.size()) throw ApiProblem.invalid("localityId");
        if (sort == Sort.RELEVANCE && q.isEmpty()) throw ApiProblem.invalid("sort");
        boolean hasPay = minPayPaise != null || maxPayPaise != null;
        boolean hasInvestment = minInvestmentPaise != null || maxInvestmentPaise != null;
        if (employmentType != null && type != Type.JOB) throw ApiProblem.invalid("employmentType");
        if ((hasPay && payPeriod == null) || (payPeriod != null && type != Type.JOB))
            throw ApiProblem.invalid("payPeriod");
        if (hasInvestment && type != Type.PARTNERSHIP && type != Type.FRANCHISE)
            throw ApiProblem.invalid("type");
        if (min() != null && max() != null && min() > max())
            throw ApiProblem.invalid(type == Type.JOB ? "maxPayPaise" : "maxInvestmentPaise");
    }

    Long min() { return type == Type.JOB ? minPayPaise : minInvestmentPaise; }
    Long max() { return type == Type.JOB ? maxPayPaise : maxInvestmentPaise; }

    String binding(int priority) {
        return "discovery-v2|" + sort + "|" + priority + "|" + localityId.stream().sorted().toList()
                + "|" + type + "|" + businessId + "|" + contentLanguage
                + "|" + employmentType + "|" + payPeriod + "|" + min() + "|" + max() + "|" + q;
    }
}
