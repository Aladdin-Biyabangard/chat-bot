package az.ingress.aichatbot.exceptions;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ExceptionConstants {

    UNEXPECTED_EXCEPTION("UNEXPECTED_EXCEPTION", "Unexpected exception with method: %s"),
    EXPIRED_REFRESH_TOKEN_EXCEPTION("EXPIRED_REFRESH_TOKEN_EXCEPTION", "Refresh token expired at: %s"),
    NOT_FOUND("NOT_FOUND", "%s not found with id: %s"),
    ALREADY_EXISTS("ALREADY_EXISTS", "%s already exists with value: %s"),
    BAD_EXCEPTION("BAD_EXCEPTION", "BAd exception: %s"),
    UNAUTHORIZED("UNAUTHORIZED", "No authenticated user found with id: %s"),
    FORBIDDEN("FORBIDDEN", "Not allowed with id: %s"),
    INVALID_CREDENTIALS("INVALID_CREDENTIALS",
            "The email or password you entered is incorrect. Please try again.");

    private final String code;
    private final String message;

    // Dynamic message generator
    public String formatMessage(Object... args) {
        return String.format(message, args);
    }

    // Dynamic code generator, optional
    public String formatCode(String entity) {
        return code + "_" + entity.toUpperCase();
    }
}
