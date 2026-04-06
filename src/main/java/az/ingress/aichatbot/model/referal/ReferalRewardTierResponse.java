package az.ingress.aichatbot.model.referal;

import jakarta.persistence.Column;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReferalRewardTierResponse {

    private Long id;

    private int pointsThreshold;

    private String giftTitle;

    private String giftDescription;

    private String coverImage;

    @Column(length = 500)
    private String iconImage;

    private int displayOrder;

    /** Yalnız cari user üçün siyahıda: xalı kifayət edirmi. */
    private Boolean unlocked;
}
