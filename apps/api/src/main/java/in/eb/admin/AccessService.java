package in.eb.admin;

import in.eb.*;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static in.eb.admin.AccessRepository.*;

@Service
@Transactional(readOnly=true)
class AccessService {
    private final AccessRepository repository;
    private final Pages pages;
    AccessService(AccessRepository repository, Pages pages) {
        this.repository=repository;
        this.pages=pages;
    }

    Pages.Page<Entry> accounts(UUID actor, Status status, UUID id, int limit, String cursor) {
        return pages.read(limit,cursor,"accounts/"+actor+"/"+status+"/"+id,
                w->repository.accounts(actor,status,id,w),item->new Cursor.Position(item.createdAt(),item.id()));
    }

    Entry detail(UUID actor, UUID id) { return repository.read(actor,id,false); }

    @Transactional
    Entry change(UUID actor, UUID id, String tag, Status next, Reason reason) {
        var entry=repository.read(actor,id,true);
        Versions.require(tag,Versions.tag(id,entry.version()));
        if (entry.status()==next) throw new ApiProblem(409,"UNCHANGED_STATUS");
        if ((next==Status.ACTIVE)!=(reason==Reason.REVIEW_CLEARED)) throw ApiProblem.invalid("reason");
        repository.change(actor,entry,next,reason);
        return detail(actor,id);
    }

    Pages.Page<Event> history(UUID actor, UUID request, UUID subject, int limit, String cursor) {
        return pages.read(limit,cursor,"decisions/"+actor+"/"+request+"/"+subject,
                w->repository.events(request,subject,w),e->new Cursor.Position(e.occurredAt(),e.id()));
    }
}
