package ru.itmo.soa.workers.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.stream.Collectors;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import ru.itmo.soa.workers.contract.WorkerFault;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String PARAMS_ERROR = "Некорректные параметры запроса";
    private static final String FORMAT_ERROR = "Некорректный формат тела запроса";
    private static final String CONSTRAINT_ERROR = "Нарушены ограничения полей";
    private static final String INTERNAL_ERROR = "Внутренняя ошибка сервера при выполнении запроса";

    @ExceptionHandler(WorkerFault.class)
    public ResponseEntity<Object> handleWorkerFault(WorkerFault fault) {
        var error = fault.getFaultInfo();
        HttpStatus status = switch (error.getCode()) {
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case CONSTRAINT_VIOLATION -> HttpStatus.UNPROCESSABLE_ENTITY;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        return respond(status, error.getMessage(), error.getDetails().stream()
                .map(detail -> new ErrorDetail(detail.getField(), detail.getIssue())).toList());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex) {
        java.util.logging.Logger.getLogger(ApiExceptionHandler.class.getName())
                .log(Level.SEVERE, "Worker REST call failed", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR, List.of());
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        String field = ex instanceof MethodArgumentTypeMismatchException mismatch
                ? mismatch.getName() : ex.getPropertyName();
        return respond(HttpStatus.BAD_REQUEST, PARAMS_ERROR, List.of(new ErrorDetail(field,
                "Некорректное значение '" + ex.getValue() + "'")));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        if (ex.getCause() instanceof InvalidFormatException invalid
                && invalid.getTargetType() != null && invalid.getTargetType().isEnum()) {
            return respond(HttpStatus.UNPROCESSABLE_ENTITY, CONSTRAINT_ERROR, List.of(new ErrorDetail(path(invalid),
                    "Недопустимое значение '" + invalid.getValue() + "'. Допустимые: "
                            + Arrays.stream(invalid.getTargetType().getEnumConstants()).map(Object::toString)
                            .collect(Collectors.joining(", ")))));
        }
        if (ex.getCause() instanceof UnrecognizedPropertyException unrecognized) {
            return respond(HttpStatus.BAD_REQUEST, FORMAT_ERROR, List.of(new ErrorDetail(path(unrecognized), "Неизвестное поле")));
        }
        if (ex.getCause() instanceof MismatchedInputException mismatched && mismatched.getTargetType() != null) {
            return respond(HttpStatus.BAD_REQUEST, FORMAT_ERROR, List.of(new ErrorDetail(path(mismatched),
                    "Ожидалось значение типа " + mismatched.getTargetType().getSimpleName())));
        }
        return respond(HttpStatus.BAD_REQUEST, FORMAT_ERROR, List.of(new ErrorDetail("body",
                "Тело запроса отсутствует или не является корректным JSON")));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
                                                                     HttpHeaders headers, HttpStatusCode status,
                                                                     WebRequest request) {
        return respond(HttpStatus.BAD_REQUEST, FORMAT_ERROR, List.of(new ErrorDetail("Content-Type",
                "Ожидается application/json, получено '" + ex.getContentType() + "'")));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        return ResponseEntity.status(status).headers(headers)
                .body(new ErrorResponse(HttpStatus.valueOf(status.value()).getReasonPhrase(), List.of()));
    }

    private static ResponseEntity<Object> respond(HttpStatus status, String message, List<ErrorDetail> details) {
        return ResponseEntity.status(status).body(new ErrorResponse(message, details));
    }

    private static String path(JsonMappingException ex) {
        return ex.getPath().stream().map(JsonMappingException.Reference::getFieldName).collect(Collectors.joining("."));
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    record ErrorResponse(String message, List<ErrorDetail> details) {
    }

    record ErrorDetail(String field, String issue) {
    }
}
