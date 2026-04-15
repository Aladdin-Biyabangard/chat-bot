package az.ingress.aichatbot.model.referral;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class ReferralSocialProofVerifyResponse {

    boolean approved;
    String reason;
}
