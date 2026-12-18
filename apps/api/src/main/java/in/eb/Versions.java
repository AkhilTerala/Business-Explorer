package in.eb;

import java.util.UUID;

public final class Versions {
    private Versions() {}

    public static String tag(UUID id, long version) {
        return "\"" + id + "-" + version + "\"";
    }

    public static void require(String received, String current) {
        if (received == null) throw new ApiProblem(428, "VERSION_REQUIRED");
        if (!current.equals(received)) throw new ApiProblem(412, "STALE_VERSION");
    }
}
