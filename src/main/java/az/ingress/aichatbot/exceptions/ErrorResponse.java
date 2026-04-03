package az.ingress.aichatbot.exceptions;

public record ErrorResponse(
        String code,
        String message) {
}