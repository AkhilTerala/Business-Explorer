package in.eb.discovery;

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
    static class Unavailable extends RuntimeException {}
    static class BadCursor extends RuntimeException {}
    static class InvalidFilter extends RuntimeException {
        final String field;
        InvalidFilter(String field) { this.field = field; }
    }

    private static ProblemDetail problem(int status, String code, String title) {
        var problem = ProblemDetail.forStatus(status);
        problem.setTitle(title);
        problem.setType(URI.create("urn:eb:problem:" + code));
        problem.setProperty("code", code);
        problem.setProperty("traceId", UUID.randomUUID().toString());
        return problem;
    }

    public static void forbidden(HttpServletResponse response) throws IOException {
        response.setStatus(403);
        response.setContentType("application/problem+json");
        response.getWriter().write("""
            {"type":"urn:eb:problem:FORBIDDEN","status":403,"code":"FORBIDDEN","title":"Access denied","traceId":"%s"}
            """.formatted(UUID.randomUUID()));
    }

    @ExceptionHandler(Unavailable.class)
    ProblemDetail missing() {
        return problem(404, "UNAVAILABLE", "This resource is unavailable");
    }

    @ExceptionHandler(BadCursor.class)
    ProblemDetail badCursor() {
        return problem(400, "INVALID_CURSOR", "Restart this search");
    }

    @ExceptionHandler({BindException.class, InvalidFilter.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail invalid(Exception error) {
        String field = switch (error) {
            case InvalidFilter filter -> filter.field;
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
        LoggerFactory.getLogger(Problems.class).error("Discovery failure {} ({})",
                result.getProperties().get("traceId"), error.getClass().getSimpleName());
        return result;
    }
}
