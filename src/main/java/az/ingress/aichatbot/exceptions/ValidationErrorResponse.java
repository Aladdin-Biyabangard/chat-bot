package az.ingress.aichatbot.exceptions;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

@Data
@AllArgsConstructor
public class ValidationErrorResponse {
    private String code;
    private String message;
    private Map<String, String> errors;
}
