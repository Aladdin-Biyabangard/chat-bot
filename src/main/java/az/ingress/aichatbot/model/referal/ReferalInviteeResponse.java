package az.ingress.aichatbot.model.referal;

import az.ingress.aichatbot.dao.entity.EntityStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class ReferalInviteeResponse {

    Long invitedUserId;
    String email;
    String firstName;
    String lastName;
    /** Dəvət olunanın hesab yaradılma vaxtı (signup). */
    LocalDateTime registeredAt;
    EntityStatus referralStatus;
}
