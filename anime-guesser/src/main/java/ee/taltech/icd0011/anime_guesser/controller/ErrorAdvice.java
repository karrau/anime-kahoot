package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.model.validation.ValidationError;
import ee.taltech.icd0011.anime_guesser.model.validation.ValidationErrors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestControllerAdvice
public class ErrorAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(ErrorAdvice.class.getName());

    /** Returns the response status and error message from a ResponseStatusException. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException ex) {
        LOG.warn("Request failed: {}", ex.getReason(), ex);
        String message = ex.getReason() == null ? "request failed" : ex.getReason();
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", message));
    }

    /** Returns an authentication failure as a normal client error, not a server error. */
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, String> handleAuthenticationFailure(AuthenticationException ex) {
        LOG.warn("Authentication failed");
        return Map.of("error", "invalid username or password");
    }

    //Vigane request body
    /** Converts unreadable request bodies into a client-facing 400 response. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidBody(HttpMessageNotReadableException ex) {
        LOG.error("Invalid body", ex);
        return Map.of("error", "invalid request body");
    }


    //@Valid valideerimise püüdmine
    /** Converts bean validation failures into a list of field-level errors. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ValidationErrors handleValidationErrors(MethodArgumentNotValidException e) {
        LOG.error("Validation errors", e);
        ValidationErrors errors = new ValidationErrors();
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()) {
            errors.getErrors().add(new ValidationError(
                    fieldError.getField(), fieldError.getDefaultMessage())
            );
        }
        return errors;
    }

    //Kõik muud püüdmata vead
    /** Logs unhandled exceptions and returns a generic 500 response. */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, String> handleInternalServerError(Exception ex) {
        LOG.error("Internal server error", ex);
        return Map.of("error", "internal server error");
    }
}
