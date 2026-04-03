package az.ingress.aichatbot.exceptions;

public class FileUpdateException extends RuntimeException {
    private String code;

    public FileUpdateException(String code, String message) {
        super(message);
        this.code = code;
    }
}
