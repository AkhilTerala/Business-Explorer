package in.eb;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class Pages {
    public record Page<T>(List<T> items, String nextCursor) {}
    public record Window(Timestamp time, UUID id, int size) {}

    private final Cursor cursors;
    Pages(Cursor cursors) { this.cursors = cursors; }

    public <T> Page<T> read(int limit, String token, String scope, Function<Window, List<T>> fetch,
                            Function<T, Cursor.Position> position) {
        if (limit < 1 || limit > 50) throw ApiProblem.invalid("limit");
        var after = cursors.decode(token, scope);
        var rows = fetch.apply(new Window(after == null ? null : Timestamp.from(after.time()),
                after == null ? null : after.id(), limit + 1));
        if (rows.size() <= limit) return new Page<>(rows, null);
        return new Page<>(rows.subList(0, limit), cursors.encode(position.apply(rows.get(limit - 1)), scope));
    }
}
