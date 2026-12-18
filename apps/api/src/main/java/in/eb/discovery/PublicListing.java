package in.eb.discovery;

import in.eb.ListingTypes.*;
import static in.eb.discovery.Views.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "public_listing")
class PublicListing {
    @Id UUID id;
    UUID businessId;
    String businessName;
    String sector;
    boolean sample;
    @Enumerated(EnumType.STRING) Type type;
    String title;
    String description;
    String contentLanguage;
    UUID localityId;
    String nameEn;
    String nameTe;
    Instant publishedAt;
    Instant expiresAt;
    @Enumerated(EnumType.STRING) Employment employmentKind;
    @Enumerated(EnumType.STRING) Period payPeriod;
    String workHours;
    @Column(columnDefinition = "text[]") String[] skills;
    String role;
    String ownershipTerms;
    String profitTerms;
    String authorizationSummary;
    long minPaise;
    long maxPaise;

    Listing toListing() {
        var money = new Money(minPaise, maxPaise);
        Terms terms = switch (type) {
            case JOB -> new Job(employmentKind, money, payPeriod, workHours, skills);
            case PARTNERSHIP -> new Partnership(role, money, ownershipTerms, profitTerms);
            case FRANCHISE -> new Franchise(money, authorizationSummary);
        };
        return new Listing(id, new Business(businessId, businessName, sector, sample, true),
                type, title, description, contentLanguage, new Locality(localityId, nameEn, nameTe),
                publishedAt, expiresAt, terms);
    }
}
