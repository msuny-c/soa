package ru.itmo.soa.workers.error;

import java.util.List;
import lombok.Getter;
import ru.itmo.soa.workers.dto.ErrorDetail;

@Getter
public class ApiException extends RuntimeException {

    public enum Kind {
        INVALID_REQUEST,
        NOT_FOUND,
        CONFLICT,
        CONSTRAINT_VIOLATION
    }

    private final Kind kind;
    private final List<ErrorDetail> details;

    public ApiException(Kind kind, String message, List<ErrorDetail> details) {
        super(message);
        this.kind = kind;
        this.details = details;
    }

    public static ApiException invalidRequest(String message, String field, String issue) {
        return new ApiException(Kind.INVALID_REQUEST, message, List.of(new ErrorDetail(field, issue)));
    }

    public static ApiException constraintViolation(String message, String field, String issue) {
        return new ApiException(Kind.CONSTRAINT_VIOLATION, message, List.of(new ErrorDetail(field, issue)));
    }

    public static ApiException notFound(String message) {
        return new ApiException(Kind.NOT_FOUND, message, List.of());
    }

    public static ApiException conflict(String message) {
        return new ApiException(Kind.CONFLICT, message, List.of());
    }
}
