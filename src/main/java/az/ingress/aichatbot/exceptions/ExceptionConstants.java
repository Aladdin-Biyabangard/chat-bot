package az.ingress.aichatbot.exceptions;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ExceptionConstants {

    UNEXPECTED_EXCEPTION("UNEXPECTED_EXCEPTION", "Unexpected exception with method: %s"),
    BAD_EXCEPTION("BAD_EXCEPTION", "BAd exception: %s");

    private final String code;
    private final String message;

    public String formatMessage(Object... args) {
        return String.format(message, args);
    }

    public String formatCode(String entity) {
        return code + "_" + entity.toUpperCase();
    }
}
