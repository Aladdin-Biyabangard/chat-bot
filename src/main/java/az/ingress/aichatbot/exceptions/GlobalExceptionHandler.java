package az.ingress.aichatbot.exceptions;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.LocaleResolver;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static az.ingress.aichatbot.exceptions.ExceptionConstants.UNEXPECTED_EXCEPTION;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.PAYMENT_REQUIRED;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Hidden
@RestControllerAdvice
@RequiredArgsConstructor
@Slf4j
public class GlobalExceptionHandler {

    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    // ── Helper ──────────────────────────────────────────────────────────────

    private Locale resolveLocale(HttpServletRequest request) {
        return localeResolver.resolveLocale(request);
    }

    /**
     * Looks up a localized message by code. Falls back to the given
     * defaultMessage when no key is found in the properties file.
     */
    private String localize(String code, Locale locale, String defaultMessage) {
        return localize(code, null, locale, defaultMessage);
    }

    private String localize(String code, Object[] args, Locale locale, String defaultMessage) {
        try {
            return messageSource.getMessage(code, args, defaultMessage, locale);
        } catch (Exception e) {
            return defaultMessage;
        }
    }

    private Optional<org.hibernate.exception.ConstraintViolationException> findHibernateConstraintViolation(Throwable throwable) {
        Throwable current = throwable;
        while (current != null && current.getCause() != current) {
            if (current instanceof org.hibernate.exception.ConstraintViolationException violationException) {
                return Optional.of(violationException);
            }
            current = current.getCause();
        }
        return Optional.empty();
    }

    private Throwable findRootCause(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root;
    }

    private String resolveConstraintDetails(DataIntegrityViolationException ex) {
        StringBuilder details = new StringBuilder();

        if (ex.getMessage() != null) {
            details.append(ex.getMessage()).append(' ');
        }

        Throwable root = findRootCause(ex);
        if (root != null && root.getMessage() != null) {
            details.append(root.getMessage()).append(' ');
        }

        findHibernateConstraintViolation(ex).ifPresent(violationException -> {
            if (violationException.getConstraintName() != null) {
                details.append(violationException.getConstraintName()).append(' ');
            }
            if (violationException.getSQLException() != null
                    && violationException.getSQLException().getSQLState() != null) {
                details.append("SQLSTATE:")
                        .append(violationException.getSQLException().getSQLState());
            }
        });

        return details.toString().toLowerCase(Locale.ROOT);
    }

    @ExceptionHandler(MailException.class)
    @ResponseStatus(SERVICE_UNAVAILABLE)
    public ErrorResponse handleMailException(MailException ex, HttpServletRequest request) {
        log.error("Email could not be sent", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(
                "MAIL_SEND_FAILED",
                localize("MAIL_SEND_FAILED", locale,
                        "We could not send the email. Check spam/promotions, try again later, or contact support if it continues.")
        );
    }

    // ── Generic catch-all ───────────────────────────────────────────────────

    @ExceptionHandler(Exception.class)
    @ResponseStatus(INTERNAL_SERVER_ERROR)
    public ErrorResponse handle(Exception ex, HttpServletRequest request) {
        log.error("Unexpected exception occurred", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(
                UNEXPECTED_EXCEPTION.getCode(),
                localize(UNEXPECTED_EXCEPTION.getCode(), locale,
                        "An unexpected error occurred. Please try again later or contact support if the problem persists.")
        );
    }

    // ── Validation ──────────────────────────────────────────────────────────

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(BAD_REQUEST)
    public ValidationErrorResponse handleValidationException(MethodArgumentNotValidException ex,
                                                             HttpServletRequest request) {
        Locale locale = resolveLocale(request);
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.put(error.getField(), error.getDefaultMessage())
        );

        String userMessage = localize("VALIDATION_FAILED", locale, "Please correct the following errors.");
        if (!fieldErrors.isEmpty()) {
            userMessage = fieldErrors.values().iterator().next();
        }

        return new ValidationErrorResponse(
                "VALIDATION_FAILED",
                userMessage,
                fieldErrors
        );
    }

//    @ExceptionHandler(ConstraintViolationException.class)
//    @ResponseStatus(BAD_REQUEST)
//    public ValidationErrorResponse handleConstraintViolationException(ConstraintViolationException ex,
//                                                                      HttpServletRequest request) {
//        Locale locale = resolveLocale(request);
//        Map<String, String> fieldErrors = new HashMap<>();
//        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
//            String fieldName = violation.getPropertyPath().toString();
//            String message = violation.getMessage();
//            fieldErrors.put(fieldName, message);
//        }
//
//        String userMessage = localize("VALIDATION_FAILED", locale, "Please correct the following errors.");
//        if (!fieldErrors.isEmpty()) {
//            userMessage = fieldErrors.values().iterator().next();
//        }
//
//        return new ValidationErrorResponse(
//                "VALIDATION_FAILED",
//                userMessage,
//                fieldErrors
//        );
//    }

    // ── Data integrity ──────────────────────────────────────────────────────

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(CONFLICT)
    public ErrorResponse handleDataIntegrityViolationException(DataIntegrityViolationException ex,
                                                               HttpServletRequest request) {
        log.error("Data integrity violation", ex);
        Locale locale = resolveLocale(request);
        String details = resolveConstraintDetails(ex);

        if (details.contains("sqlstate:23505")
                || details.contains("duplicate key")
                || details.contains("unique constraint")
                || details.contains("unique index")) {
            return new ErrorResponse("CONSTRAINT_UNIQUE",
                    localize("CONSTRAINT_UNIQUE", locale,
                            "This record already exists. Please use a different value."));
        }

        if (details.contains("sqlstate:23503")
                || details.contains("foreign key constraint")
                || details.contains("violates foreign key")) {
            return new ErrorResponse("CONSTRAINT_FOREIGN_KEY",
                    localize("CONSTRAINT_FOREIGN_KEY", locale,
                            "This record cannot be deleted or modified because it is being used by other records."));
        }

        if (details.contains("sqlstate:23502")
                || details.contains("not-null constraint")
                || details.contains("null value in column")
                || details.contains("cannot be null")) {
            return new ErrorResponse("CONSTRAINT_NOT_NULL",
                    localize("CONSTRAINT_NOT_NULL", locale,
                            "Required fields are missing. Please check your input."));
        }

        if (details.contains("sqlstate:23514") || details.contains("check constraint")) {
            return new ErrorResponse("CONSTRAINT_CHECK",
                    localize("CONSTRAINT_CHECK", locale,
                            "Provided data does not satisfy required constraints."));
        }

        return new ErrorResponse("CONSTRAINT_GENERIC",
                localize("CONSTRAINT_GENERIC", locale,
                        "This operation cannot be completed due to data integrity constraints. Please check your input."));
    }

    // ── Request parsing errors ──────────────────────────────────────────────

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(BAD_REQUEST)
    public ErrorResponse handleHttpMessageNotReadableException(HttpMessageNotReadableException ex,
                                                               HttpServletRequest request) {
        log.error("Invalid request body", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse("INVALID_REQUEST",
                localize("INVALID_REQUEST", locale,
                        "The request data is invalid or malformed. Please check your input and try again."));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(BAD_REQUEST)
    public ErrorResponse handleMissingServletRequestParameterException(MissingServletRequestParameterException ex,
                                                                       HttpServletRequest request) {
        log.error("Missing request parameter", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse("MISSING_PARAMETER",
                localize("MISSING_PARAMETER", new Object[]{ex.getParameterName()}, locale,
                        String.format("Required parameter '%s' is missing.", ex.getParameterName())));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(BAD_REQUEST)
    public ErrorResponse handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex,
                                                                   HttpServletRequest request) {
        log.error("Method argument type mismatch", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse("INVALID_PARAMETER",
                localize("INVALID_PARAMETER", new Object[]{ex.getName()}, locale,
                        String.format("Invalid value for parameter '%s'. Please provide a valid value.", ex.getName())));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(BAD_REQUEST)
    public ErrorResponse handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException ex,
                                                                      HttpServletRequest request) {
        log.error("HTTP method not supported", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse("METHOD_NOT_SUPPORTED",
                localize("METHOD_NOT_SUPPORTED", new Object[]{ex.getMethod()}, locale,
                        String.format("HTTP method '%s' is not supported for this endpoint.", ex.getMethod())));
    }

    // ── Custom business exceptions ──────────────────────────────────────────

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(NOT_FOUND)
    public ErrorResponse handle(NotFoundException ex, HttpServletRequest request) {
        log.error("Not found exception: " + ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(ex.getCode(),
                localize(ex.getCode(), locale, ex.getMessage()));
    }

    @ExceptionHandler(BadException.class)
    @ResponseStatus(BAD_REQUEST)
    public ErrorResponse handle(BadException ex, HttpServletRequest request) {
        log.error("Bad exception: " + ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(ex.getCode(),
                localize(ex.getCode(), ex.getArgs(), locale, ex.getMessage()));
    }

    @ExceptionHandler(UnauthorizedException.class)
    @ResponseStatus(UNAUTHORIZED)
    public ErrorResponse handle(UnauthorizedException ex, HttpServletRequest request) {
        log.error("Unauthorized exception: ", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(ex.getCode(),
                localize(ex.getCode(), locale, ex.getMessage()));
    }

    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(FORBIDDEN)
    public ErrorResponse handle(ForbiddenException ex, HttpServletRequest request) {
        log.error("Forbidden exception: ", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(ex.getCode(),
                localize(ex.getCode(), locale, ex.getMessage()));
    }

    @ExceptionHandler(AlreadyExistsException.class)
    @ResponseStatus(CONFLICT)
    public ErrorResponse handle(AlreadyExistsException ex, HttpServletRequest request) {
        log.error("Already exception: ", ex);
        String message = ex.getMessage();
        if (message == null || message.isEmpty()) {
            Locale locale = resolveLocale(request);
            message = localize(ex.getCode(), locale, "This record already exists.");
        }
        return new ErrorResponse(ex.getCode(), message);
    }

    @ExceptionHandler(ExpiredRefreshTokenException.class)
    @ResponseStatus(UNAUTHORIZED)
    public ErrorResponse handle(ExpiredRefreshTokenException ex, HttpServletRequest request) {
        log.error("Expired refresh token exception: ", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse(ex.getCode(),
                localize(ex.getCode(), locale, ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(BAD_REQUEST)
    public ErrorResponse handle(IllegalArgumentException ex, HttpServletRequest request) {
        log.error("IllegalArgumentException", ex);
        Locale locale = resolveLocale(request);
        String message = ex.getMessage();
        if (message != null && !message.contains("java.") && !message.contains("at ")) {
            return new ErrorResponse("INVALID_ARGUMENT",
                    localize(message, locale, message));
        }
        return new ErrorResponse("INVALID_ARGUMENT",
                localize("INVALID_ARGUMENT", locale,
                        "Invalid input provided. Please check your data and try again."));
    }

    @ExceptionHandler(PaymentStatusException.class)
    @ResponseStatus(PAYMENT_REQUIRED)
    public ErrorResponse handle(PaymentStatusException ex, HttpServletRequest request) {
        log.error("PaymentStatusException: ", ex);
        Locale locale = resolveLocale(request);
        return new ErrorResponse("PAYMENT_REQUIRED",
                localize("PAYMENT_REQUIRED", locale, ex.getMessage()));
    }
}
