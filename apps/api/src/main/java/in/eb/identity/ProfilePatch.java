package in.eb.identity;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

class ProfilePatch {
    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 80) @Pattern(regexp = "[^\\p{Cc}]+")
    String displayName;

    @JsonSetter(nulls = Nulls.FAIL)
    @Pattern(regexp = "en|te")
    String language;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 20)
    List<@NotBlank @Size(max = 50) @Pattern(regexp = "[^\\p{Cc}]+") String> skills;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 20)
    List<@NotBlank @Size(max = 50) @Pattern(regexp = "[^\\p{Cc}]+") String> interests;

    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 500) @Pattern(regexp = "[^\\p{Cc}&&[^\\n\\r]]*")
    String experience;

    UUID localityId;
    boolean localityProvided;
    @PositiveOrZero @Max(9007199254740991L) Long investmentBudgetPaise;
    boolean budgetProvided;

    // Omission preserves the previous value. An explicit null clears the preference.
    @JsonSetter("localityId")
    void locality(UUID value) {
        localityProvided = true;
        localityId = value;
    }

    @JsonSetter("investmentBudgetPaise")
    void budget(Long value) {
        budgetProvided = true;
        investmentBudgetPaise = value;
    }
}
