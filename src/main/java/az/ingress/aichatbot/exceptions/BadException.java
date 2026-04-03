package az.ingress.aichatbot.exceptions;

import lombok.Getter;

@Getter
public class BadException extends RuntimeException {
    private final String code;
    private final Object[] args;

    public BadException(String code, String message) {
        super(message);
        this.code = code;
        this.args = null;
    }

    public BadException(String code, String message, Object... args) {
        super(message);
        this.code = code;
        this.args = args;
    }
}
