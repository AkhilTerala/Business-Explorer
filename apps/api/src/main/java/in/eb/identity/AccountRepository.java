package in.eb.identity;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByIdAndStatus(UUID id, String status);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM locality WHERE id = :id AND enabled)", nativeQuery = true)
    boolean enabledLocality(UUID id);
}
