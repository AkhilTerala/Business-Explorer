package in.eb.opportunities;

import in.eb.ListingTypes.*;
import in.eb.Versions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record ManagedListing(UUID id, UUID businessId, String businessName, String businessStatus, Type type,
                      String title, String description, UUID localityId, String contentLanguage,
                      Instant expiresAt, Instant createdAt, String status, long version, Details details,
                      Instant submittedAt, String feedback, Instant publishedAt,
                      Instant closedAt, String closureReason) {
    static final String TEXT = "[^\\p{Cc}]+";
    static final long MAX = 9007199254740991L;
    record Money(@NotNull @PositiveOrZero @Max(MAX) Long minPaise,
                 @NotNull @PositiveOrZero @Max(MAX) Long maxPaise) {}
    sealed interface Details permits Job, Partner, Franchise {}
    record Job(Employment employmentType, @Valid Money pay, Period payPeriod,
               @Size(max=160) @Pattern(regexp=TEXT) String workHours,
               @Size(max=20) List<@NotBlank @Size(max=50) @Pattern(regexp=TEXT) String> skills) implements Details {}
    record Partner(@Size(max=160) @Pattern(regexp=TEXT) String role, @Valid Money capital,
                   @Size(max=500) @Pattern(regexp=TEXT) String ownershipTerms,
                   @Size(max=500) @Pattern(regexp=TEXT) String profitTerms) implements Details {}
    record Franchise(@Valid Money investment,
                     @Size(max=500) @Pattern(regexp=TEXT) String authorizationSummary,
                     UUID authorizationEvidenceId) implements Details {}

    String tag() { return Versions.tag(id, version); }
}
