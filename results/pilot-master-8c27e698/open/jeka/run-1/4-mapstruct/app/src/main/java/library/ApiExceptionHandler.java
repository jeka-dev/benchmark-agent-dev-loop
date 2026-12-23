package library;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

/** Error responses are RFC 9457 problem details. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** Answers 422 if a value is missing or blank, and 400 if values are only invalid for another reason. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> blanks = e.getFieldErrors().stream()
                .filter(error -> "NotBlank".equals(error.getCode()))
                .toList();
        FieldError error = blanks.isEmpty() ? e.getFieldErrors().getFirst() : blanks.getFirst();
        HttpStatusCode newStatus = blanks.isEmpty() ? status : HttpStatus.UNPROCESSABLE_CONTENT;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(newStatus,
                error.getField() + " " + error.getDefaultMessage());
        return handleExceptionInternal(e, body, headers, newStatus, request);
    }

}
