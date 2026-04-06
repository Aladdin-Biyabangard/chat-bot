package az.ingress.aichatbot.model.referal;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ReferalRewardProgressResponse {

    /**
     * Bütün referral proqramları üzrə: (hər proqramda ACTIVE dəvət sayı × həmin proqramın eachProgress) cəmi.
     */
    private double currentPoints;

    private List<ReferalRewardTierResponse> tiers;
}
