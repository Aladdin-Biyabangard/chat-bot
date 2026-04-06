package az.ingress.aichatbot.model.auth;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponseDto {
    Long id;
    String firstName;
    String lastName;
    @Builder.Default
    List<String> role = new ArrayList<>();
    String accessToken;

    /**
     * Refresh token (UUID). NOT serialized to JSON — sent as HttpOnly cookie by the controller.
     * This field is used internally to pass the token from service → controller → cookie.
     */
    @JsonIgnore
    String refreshToken;
}
