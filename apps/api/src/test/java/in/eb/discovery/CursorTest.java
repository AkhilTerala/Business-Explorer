package in.eb.discovery;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CursorTest {
    private final Cursor cursor = new Cursor();

    @Test
    void keepsPrecisionAndBindsFilters() {
        var point = new Cursor.Position(Instant.parse("2026-01-01T12:12:12.123456Z"), UUID.randomUUID());
        var token = cursor.encode(point, "JOB");
        assertEquals(point, cursor.decode(token, "JOB"));
        assertThrows(Problems.BadCursor.class, () -> cursor.decode(token, "FRANCHISE"));
        assertThrows(Problems.BadCursor.class, () -> cursor.decode("A".repeat(80), "JOB"));
        assertThrows(Problems.BadCursor.class, () -> cursor.decode("?", "JOB"));
    }
}
