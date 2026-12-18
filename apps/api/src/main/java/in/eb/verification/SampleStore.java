package in.eb.verification;

import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
class SampleStore implements EvidenceStore {
    private final JdbcTemplate db;
    SampleStore(JdbcTemplate db) { this.db = db; }

    public void put(UUID key, byte[] content) {
        db.update("INSERT INTO local_sample_object VALUES (?,?)", key, content);
    }

    public byte[] read(UUID key) {
        return db.queryForObject("SELECT content FROM local_sample_object WHERE object_key=?", byte[].class, key);
    }
}
