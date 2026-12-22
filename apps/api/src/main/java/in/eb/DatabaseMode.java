package in.eb;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.Location;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Check the selected database before Flyway can install demo data or change a schema. */
@Component
public final class DatabaseMode implements FlywayMigrationStrategy {
    private static final String SCHEMA = "classpath:db/migration";
    private static final String SAMPLES = "classpath:db/local";
    private static final Set<String> SAMPLE_SCRIPTS = Set.of("R__samples.sql", "R__sample_objects.sql");
    private final boolean local;

    public DatabaseMode(Environment environment) {
        local = environment.matchesProfiles("local");
        if (local && !Arrays.equals(environment.getActiveProfiles(), new String[]{"local"})) {
            throw new IllegalStateException("Activate the synthetic local profile explicitly and alone.");
        }
        if (!environment.getProperty("spring.flyway.enabled", Boolean.class, true)) {
            throw new IllegalStateException("EB requires Flyway to verify the database mode.");
        }
    }

    @Override
    public void migrate(Flyway flyway) {
        var expected = local ? Set.of(SCHEMA, SAMPLES) : Set.of(SCHEMA);
        var locations = Arrays.stream(flyway.getConfiguration().getLocations())
                .map(Location::getDescriptor).collect(Collectors.toSet());
        if (!expected.equals(locations)) {
            throw new IllegalStateException("Flyway locations do not match the active EB profile.");
        }

        // Repeatable scripts remain in Flyway history even when absent from the new profile.
        var applied = flyway.info().applied();
        boolean hasSchema = Arrays.stream(applied).anyMatch(m -> m.getVersion() != null);
        boolean hasSamples = Arrays.stream(applied).anyMatch(m -> SAMPLE_SCRIPTS.contains(m.getScript()));
        if ((hasSchema || hasSamples) && hasSamples != local) {
            throw new IllegalStateException("Database history conflicts with the active EB profile. "
                    + "Use separate databases for local samples and non-local deployments.");
        }
        flyway.migrate();
    }
}
