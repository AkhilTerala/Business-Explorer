package in.eb.opportunities;

import java.util.List;
import java.util.Map;

record OwnerListingPage(List<ManagedListing> items, String nextCursor, long total,
                        Map<Status, Long> statusCounts) {
    enum Status { DRAFT, PENDING, PUBLISHED, CLOSED, EXPIRED }
}
