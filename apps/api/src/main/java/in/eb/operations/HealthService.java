package in.eb.operations;

import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.stereotype.Service;

@Service
public class HealthService {
    private final ApplicationAvailability availability;
    private final DataSource database;

    public HealthService(ApplicationAvailability availability, DataSource database) {
        this.availability = availability;
        this.database = database;
    }

    public boolean live() {
        return availability.getLivenessState() == LivenessState.CORRECT;
    }

    public boolean ready() {
        if (!live() || availability.getReadinessState() != ReadinessState.ACCEPTING_TRAFFIC) return false;
        try (var connection = database.getConnection()) {
            return connection.isValid(2);
        } catch (SQLException failure) {
            return false;
        }
    }
}
