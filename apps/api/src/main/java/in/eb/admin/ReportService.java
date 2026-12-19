package in.eb.admin;

import in.eb.*;
import in.eb.businesses.BusinessService;
import in.eb.opportunities.ListingService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static in.eb.admin.Report.*;

@Service
@Transactional
class ReportService {
    private final ReportRepository reports;
    private final BusinessService businesses;
    private final ListingService listings;
    private final Audit audit;
    private final Pages pages;

    ReportService(ReportRepository reports, BusinessService businesses, ListingService listings, Audit audit, Pages pages) {
        this.reports=reports;
        this.businesses=businesses;
        this.listings=listings;
        this.audit=audit;
        this.pages=pages;
    }

    Receipt submit(UUID actor, Complaint input) {
        var report=reports.create(actor,input);
        audit.record(actor,"REPORT_FILED","REPORT",report.id(),null,"OPEN");
        return report;
    }

    Pages.Page<Receipt> mine(UUID actor, int limit, String cursor) {
        return pages.read(limit,cursor,"reports/"+actor,w->reports.mine(actor,w),
                item->new Cursor.Position(item.createdAt(),item.id()));
    }

    Pages.Page<Receipt> queue(UUID actor, Status status, UUID target, int limit, String cursor) {
        return pages.read(limit,cursor,"staff-reports/"+actor+"/"+status+"/"+target,
                w->reports.queue(actor,status,target,w),item->new Cursor.Position(item.createdAt(),item.id()));
    }

    Case detail(UUID actor, UUID id) { return reports.detail(actor,id,false); }

    Case resolve(UUID actor, UUID id, String tag, Decision input) {
        var item=reports.detail(actor,id,true);
        Versions.require(tag,Versions.tag(id,item.version()));
        if (item.report().status()!=Status.OPEN) throw new ApiProblem(409,"REPORT_RESOLVED");
        var reference=UUID.randomUUID();
        if (input.action()!=Action.NONE) {
            if (input.disposition()!=Disposition.SUBSTANTIATED) throw ApiProblem.invalid("action");
            if (input.ownerReason()==null || input.ownerReason().isBlank()) throw ApiProblem.invalid("ownerReason");
            if (input.action()==Action.SUSPEND_BUSINESS) {
                businesses.suspend(item.businessId(),actor,input.targetTag(),input.ownerReason(),reference);
            } else {
                if (item.report().targetType()!=Target.OPPORTUNITY) throw ApiProblem.invalid("action");
                listings.closeReported(actor,item.report().targetId(),input.targetTag(),input.ownerReason(),reference);
            }
        } else if (input.ownerReason()!=null || input.targetTag()!=null) {
            throw ApiProblem.invalid("action");
        }
        reports.resolve(actor,id,input,reference);
        audit.record(actor,"REPORT_"+input.disposition(),"REPORT",id,"OPEN","RESOLVED",reference);
        return detail(actor,id);
    }
}
