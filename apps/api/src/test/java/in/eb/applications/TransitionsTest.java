package in.eb.applications;

import static in.eb.applications.Application.Status.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class TransitionsTest {
    @Test
    void onlyPermittedParticipantTransitionsArePossible() {
        for (var before : values()) for (var after : values()) {
            boolean open = before == SUBMITTED || before == SHORTLISTED;
            assertEquals(open && after == WITHDRAWN, before.allows(after,true));
            assertEquals((open && after == REJECTED) || (before == SUBMITTED && after == SHORTLISTED)
                    || (before == SHORTLISTED && after == ACCEPTED), before.allows(after,false));
        }
    }
}
