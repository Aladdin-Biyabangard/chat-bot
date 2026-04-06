package az.ingress.aichatbot.model.referal;

import lombok.Data;

import java.util.List;

/**
 * Referal proqramı redaktəsi: proqram id path-də verilir; referal kod dəyişdirilə bilməz.
 */
@Data
public class ReferalProgramUpdateRequest {

    private String highlight;

    private String title;

    private String subtitle;

    private Double eachProgress;

    private String progressHint;

    private List<String> badges;
}
