package in.eb.admin;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;

final class Report {
    enum Target { OPPORTUNITY, BUSINESS }
    enum Category { DEPOSIT, MISLEADING, ABUSE, OTHER }
    enum Status { OPEN, RESOLVED }
    enum Action { NONE, CLOSE_LISTING, SUSPEND_BUSINESS }
    enum Disposition { SUBSTANTIATED, DISMISSED }

    private static final String TEXT = "[^\\p{Cc}&&[^\\n\\r]]*";
    record Complaint(@NotNull Target targetType, @NotNull UUID targetId, @NotNull Category reason,
                     @NotNull @Size(max=1000) @Pattern(regexp=TEXT) String description) {}
    record Decision(@NotNull Disposition disposition, @NotBlank @Size(max=500) @Pattern(regexp=TEXT) String reason,
                    @NotNull Action action, @Size(max=500) @Pattern(regexp=TEXT) String ownerReason,
                    @Size(max=100) String targetTag) {}
    record Receipt(UUID id, Target targetType, UUID targetId, String targetName, Category reason,
                   Instant createdAt, Status status, Disposition disposition) {}
    record Case(Receipt report, UUID businessId, String description, long version, String resolution,
                String action, Instant resolvedAt, UUID auditReference) {}
}
