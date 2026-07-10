package in.nyaya.common.api;

import java.net.URI;
import java.time.Instant;
import java.util.List;

public record ApiProblem(
        URI type,
        String title,
        int status,
        String detail,
        String instance,
        String traceId,
        Instant timestamp,
        List<FieldViolation> violations) {

    public record FieldViolation(String field, String message) {}
}
