package in.eb.verification;

import java.util.UUID;

interface EvidenceStore {
    void put(UUID key, byte[] content);
    byte[] read(UUID key);
}
