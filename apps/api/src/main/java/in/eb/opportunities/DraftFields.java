package in.eb.opportunities;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import in.eb.ApiProblem;
import in.eb.ListingTypes.Type;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import static in.eb.opportunities.ManagedListing.*;

class DraftFields {
    @JsonSetter(nulls=Nulls.FAIL) Type type;
    @JsonSetter(nulls=Nulls.FAIL) @Size(max=120) @Pattern(regexp=TEXT) String title;
    @JsonSetter(nulls=Nulls.FAIL) @Size(max=2000) @Pattern(regexp="[^\\p{Cc}&&[^\\n\\r]]+") String description;
    @JsonSetter(nulls=Nulls.FAIL) @Pattern(regexp="en|te") String contentLanguage;
    @JsonSetter(nulls=Nulls.FAIL) UUID localityId;
    @JsonSetter(nulls=Nulls.FAIL) Instant expiresAt;
    @JsonSetter(nulls=Nulls.FAIL) ObjectNode details;

    record Draft(Type type, String title, String description, UUID localityId, String contentLanguage,
                 Instant expiresAt, Details details) {}

    Draft resolve(ManagedListing current, JsonMapper json, Validator validator) {
        if (current != null) {
            if (type != null && type != current.type()) throw ApiProblem.invalid("type");
            if (title == null && description == null && contentLanguage == null && localityId == null
                    && expiresAt == null && details == null) throw ApiProblem.invalid("draft");
            type = current.type();
            if (title == null) title = current.title();
            if (description == null) description = current.description();
            if (localityId == null) localityId = current.localityId();
            if (contentLanguage == null) contentLanguage = current.contentLanguage();
            if (expiresAt == null) expiresAt = current.expiresAt();
        }
        if (type == null) throw ApiProblem.invalid("type");
        if (title == null || title.isBlank()) throw ApiProblem.invalid("title");
        if (description == null || description.isBlank()) throw ApiProblem.invalid("description");
        if (contentLanguage == null) throw ApiProblem.invalid("contentLanguage");
        if (localityId == null) throw ApiProblem.invalid("localityId");
        if (expiresAt == null || !expiresAt.isAfter(Instant.now()) || expiresAt.isAfter(Instant.parse("9999-12-31T23:59:59Z")))
            throw ApiProblem.invalid("expiresAt");
        Details terms = details == null && current != null ? current.details() : parse(json);
        if (!validator.validate(terms).isEmpty()) throw ApiProblem.invalid("details");
        Money amount = switch (terms) {
            case Job job -> job.pay();
            case Partner partner -> partner.capital();
            case Franchise franchise -> franchise.investment();
        };
        if (amount != null && (amount.minPaise() > amount.maxPaise() || type == Type.JOB && amount.minPaise() == 0))
            throw ApiProblem.invalid("details");
        return new Draft(type, title.strip(), description.strip(), localityId, contentLanguage, expiresAt, terms);
    }

    // A supplied details object replaces the old terms. Reject fields belonging to another category.
    private Details parse(JsonMapper json) {
        var node = details == null ? json.createObjectNode() : details;
        try {
            return switch (type) {
                case JOB -> json.treeToValue(node, Job.class);
                case PARTNERSHIP -> json.treeToValue(node, Partner.class);
                case FRANCHISE -> json.treeToValue(node, Franchise.class);
            };
        } catch (JacksonException invalid) {
            throw ApiProblem.invalid("details");
        }
    }
}
