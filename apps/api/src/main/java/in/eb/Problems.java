package in.eb;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class Problems {
    private static ProblemDetail problem(int status, String code, String title) {
        var problem = ProblemDetail.forStatus(status);
        problem.setTitle(title);
        problem.setType(URI.create("urn:eb:problem:" + code));
        problem.setProperty("code", code);
        problem.setProperty("traceId", UUID.randomUUID().toString());
        return problem;
    }

    public static void denied(HttpServletResponse response, int status) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setHeader("Cache-Control", "no-store");
        String code = status == 401 ? "SESSION_REQUIRED" : "FORBIDDEN";
        response.getWriter().write("""
            {"type":"urn:eb:problem:%1$s","status":%2$d,"code":"%1$s","title":"Access denied","traceId":"%3$s"}
            """.formatted(code, status, UUID.randomUUID()));
    }

    @ExceptionHandler(ApiProblem.class)
    ProblemDetail rejected(ApiProblem error, HttpServletResponse response) {
        if (error.retryAfter > 0) response.setIntHeader("Retry-After", error.retryAfter);
        var result = problem(error.status, error.code, "Request could not be completed");
        if (error.existingId != null) result.setProperty("existingId", error.existingId);
        if (error.field != null)
            result.setProperty("fieldErrors", List.of(Map.of("field", error.field, "code", "INVALID")));
        return result;
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ProblemDetail largeFile() {
        return problem(413, "EVIDENCE_TOO_LARGE", "File exceeds the allowed size");
    }

    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    ProblemDetail mediaType() {
        return problem(415, "UNSUPPORTED_MEDIA", "Check the request content type");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, org.springframework.web.multipart.MultipartException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    ProblemDetail malformed() {
        return problem(400, "INVALID_REQUEST", "Check request fields and types");
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail conflict() {
        return problem(412, "STALE_PROFILE", "Reload the profile and review your changes");
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail invalid(Exception error) {
        String field = switch (error) {
            case BindException bind when bind.getFieldError() != null -> bind.getFieldError().getField();
            default -> "id";
        };
        var result = problem(422, "VALIDATION_ERROR", "Check the request fields");
        result.setProperty("fieldErrors", List.of(Map.of("field", field, "code", "INVALID")));
        return result;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception error) {
        var result = problem(500, "INTERNAL_ERROR", "Unable to complete this request");
        LoggerFactory.getLogger(Problems.class).error("API failure {} ({})",
                result.getProperties().get("traceId"), error.getClass().getSimpleName());
        return result;
    }
}
