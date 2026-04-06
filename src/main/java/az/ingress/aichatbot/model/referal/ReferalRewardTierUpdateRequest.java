package az.ingress.aichatbot.model.referal;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class ReferalRewardTierUpdateRequest {

    @Min(1)
    private Integer pointsThreshold;

    private String giftTitle;

    private String giftDescription;

    private Integer displayOrder;
}
