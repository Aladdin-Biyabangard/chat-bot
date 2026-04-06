package az.ingress.aichatbot.model.auth;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    private String status; // "REQUIRES_ACTIVATION", "SUCCESS"
    private String email; // Present when status requires additional verification
    private String accessToken; // Only when status is "SUCCESS"
    private Long id;
    private String firstName;
    private String lastName;
    private List<String> role;

    /**
     * Refresh token (UUID). NOT serialized to JSON — sent as HttpOnly cookie by the controller.
     * This field is used internally to pass the token from service → controller → cookie.
     */
    @JsonIgnore
    private String refreshToken;
}
