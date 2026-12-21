package in.eb.discovery;

import in.eb.ListingTypes.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

final class Views {

    record Page<T>(List<T> items, String nextCursor) {}
    record LocalityCount(UUID localityId, long count) {}
    record SearchPage(List<Listing> items, String nextCursor, long total, List<LocalityCount> localityCounts) {}
    record Locality(UUID id, String nameEn, String nameTe) {}
    record Business(UUID id, String name, String category, boolean sample, boolean verified) {}
    record Profile(Business business, Locality locality, String description, String opportunitiesUrl) {}
    record Money(long minPaise, long maxPaise) {}

    sealed interface Terms permits Job, Partnership, Franchise {}
    record Job(Employment employmentType, Money pay, Period payPeriod, String workHours, String[] skills)
            implements Terms {}
    record Partnership(String role, Money capital, String ownershipTerms, String profitTerms) implements Terms {}
    record Franchise(Money investment, String authorizationSummary) implements Terms {}

    record Listing(UUID id, Business business, Type type, String title, String description,
                   String contentLanguage, Locality locality, Instant publishedAt, Instant expiresAt, Terms details) {}
}
