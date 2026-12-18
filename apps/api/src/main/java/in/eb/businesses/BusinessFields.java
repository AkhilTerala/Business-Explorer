package in.eb.businesses;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import in.eb.ApiProblem;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import java.util.regex.Pattern;

// With field binding, omitted PATCH fields are preserved and explicit nulls are rejected.
class BusinessFields {
    @JsonSetter(nulls = Nulls.FAIL) @Size(max = 100) String name;
    @JsonSetter(nulls = Nulls.FAIL) @Size(max = 60) String category;
    @JsonSetter(nulls = Nulls.FAIL) UUID localityId;
    @JsonSetter(nulls = Nulls.FAIL) @Size(max = 600) String description;

    private static final Pattern CONTACT = Pattern.compile(
            "(?i)@|https?://|www\\.|(?:\\p{Nd}[ .()+-]*){7}|[\\p{Cc}]");

    private static String text(String field, String value) {
        if (value == null || value.isBlank() || CONTACT.matcher(value).find()) throw ApiProblem.invalid(field);
        return value.strip();
    }

    BusinessProfile merge(BusinessProfile previous) {
        if (previous != null && name == null && category == null && localityId == null && description == null)
            throw ApiProblem.invalid("profile");
        var place = localityId == null && previous != null ? previous.localityId() : localityId;
        if (place == null) throw ApiProblem.invalid("localityId");
        return new BusinessProfile(
                text("name", name == null && previous != null ? previous.name() : name),
                text("category", category == null && previous != null ? previous.category() : category), place,
                text("description", description == null && previous != null ? previous.description() : description));
    }
}
