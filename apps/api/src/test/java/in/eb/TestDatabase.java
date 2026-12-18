package in.eb;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;

/** Each HTTP suite owns a disposable schema and an independent identity key. */
public final class TestDatabase {
    private final String schema = "eb_test_" + UUID.randomUUID().toString().replace("-", "");
    private final String key = Base64.getEncoder().encodeToString(new SecureRandom().generateSeed(32));

    public void configure(DynamicPropertyRegistry properties) {
        properties.add("EB_IDENTITY_KEY", () -> key);
        properties.add("spring.flyway.default-schema", () -> schema);
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO " + schema);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> schema);
    }

    public void cleanup(JdbcTemplate jdbc) {
        jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
    }
}
