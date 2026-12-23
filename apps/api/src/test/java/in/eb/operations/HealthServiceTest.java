package in.eb.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;

class HealthServiceTest {
    @Test
    void readinessRequiresBothApplicationAcceptanceAndDatabaseConnectivity() throws Exception {
        var state = mock(ApplicationAvailability.class);
        var data = mock(DataSource.class);
        var connection = mock(Connection.class);
        var service = new HealthService(state, data);
        when(state.getLivenessState()).thenReturn(LivenessState.CORRECT);
        when(state.getReadinessState()).thenReturn(ReadinessState.REFUSING_TRAFFIC);
        assertTrue(service.live());
        assertFalse(service.ready());
        verifyNoInteractions(data);
        when(state.getReadinessState()).thenReturn(ReadinessState.ACCEPTING_TRAFFIC);
        when(data.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);
        assertTrue(service.ready());
        verify(connection).close();
        when(connection.isValid(2)).thenReturn(false);
        assertFalse(service.ready());
        when(data.getConnection()).thenThrow(new SQLException("Private database diagnostic"));
        assertFalse(service.ready());
        assertTrue(service.live());
        when(state.getLivenessState()).thenReturn(LivenessState.BROKEN);
        assertFalse(service.live());
        assertFalse(service.ready());
    }
}
