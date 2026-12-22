package in.eb;

import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DatabaseModeTest {
    @Test
    void rejectsMixedAndImplicitLocalProfiles() {
        var mixed = new MockEnvironment();
        mixed.setActiveProfiles("production", "local");
        assertThrows(IllegalStateException.class, () -> new DatabaseMode(mixed));
        var implicit = new MockEnvironment();
        implicit.setDefaultProfiles("local");
        assertThrows(IllegalStateException.class, () -> new DatabaseMode(implicit));
    }

    @Test
    void requiresTheMigrationCheck() {
        var disabled = new MockEnvironment().withProperty("spring.flyway.enabled", "false");
        assertThrows(IllegalStateException.class, () -> new DatabaseMode(disabled));
    }
}
