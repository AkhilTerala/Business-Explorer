package in.eb.admin;

import in.eb.ApiProblem;
import in.eb.ListingTypes.Type;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class MetricsService {
    static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    record Snapshot(MetricsRepository.Overview overview, MetricsRepository.Activity activity) {}

    private final MetricsRepository metrics;
    MetricsService(MetricsRepository metrics) { this.metrics = metrics; }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    Snapshot snapshot(UUID reviewer, LocalDate from, LocalDate to, UUID area, Type type) {
        long days = ChronoUnit.DAYS.between(from,to);
        if (from.getYear()<1 || to.getYear()>9999 || days<1 || days>366) throw ApiProblem.invalid("to");
        if (area!=null && !metrics.enabled(area)) throw ApiProblem.invalid("localityId");
        return new Snapshot(metrics.overview(reviewer),metrics.activity(
                from.atStartOfDay(ZONE).toOffsetDateTime(),to.atStartOfDay(ZONE).toOffsetDateTime(),area,type));
    }
}
