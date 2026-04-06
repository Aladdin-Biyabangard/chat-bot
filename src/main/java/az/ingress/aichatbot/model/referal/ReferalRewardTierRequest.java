package az.ingress.aichatbot.model.referal;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReferalRewardTierRequest {

    @NotNull
    @Min(1)
    private Integer pointsThreshold;

    @NotBlank
    private String giftTitle;

    private String giftDescription;

    private Integer displayOrder;
}
