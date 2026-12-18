package in.eb.identity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account")
@SecondaryTable(name = "seeker_profile", pkJoinColumns = @PrimaryKeyJoinColumn(name = "account_id"))
class Account {
    @Id UUID id;
    @Version long version;
    String status;
    String displayName;
    String preferredLanguage;
    Instant updatedAt;
    @Column(table = "seeker_profile") UUID localityId;
    @Column(table = "seeker_profile", columnDefinition = "text[]") String[] skills;
    @Column(table = "seeker_profile", columnDefinition = "text[]") String[] interests;
    @Column(table = "seeker_profile") String experience;
    @Column(table = "seeker_profile") Long investmentBudgetPaise;

    String etag() { return "\"" + id + "-" + version + "\""; }
}
