package in.eb;

import java.util.UUID;

/** Stable public error metadata. Never put request content into this exception. */
public class ApiProblem extends RuntimeException {
    public final int status;
    public final String code;
    public final String field;
    public final int retryAfter;
    public final UUID existingId;

    public ApiProblem(int status, String code, UUID existingId) {
        this(status, code, null, 0, existingId);
    }

    public ApiProblem(int status, String code) {
        this(status, code, null, 0);
    }

    public ApiProblem(int status, String code, String field, int retryAfter) {
        this(status, code, field, retryAfter, null);
    }

    private ApiProblem(int status, String code, String field, int retryAfter, UUID existingId) {
        super(code);
        this.existingId = existingId;
        this.status = status;
        this.code = code;
        this.field = field;
        this.retryAfter = retryAfter;
    }

    public static ApiProblem invalid(String field) {
        return new ApiProblem(422, "VALIDATION_ERROR", field, 0);
    }
}
