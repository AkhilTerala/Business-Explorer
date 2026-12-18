package in.eb.businesses;

import java.util.UUID;

public record BusinessProfile(String name, String category, UUID localityId, String description) {}
