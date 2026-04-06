package az.ingress.aichatbot.model.referal;

import lombok.Data;

import java.util.List;

@Data
public class ReferalProgramResponse {
    private String program;

    private String highlight;

    private String title;

    private String subtitle;

    private int progressCurrent;

    private int proggressGoal;

    private String progressHint;

    private List<String> badges;

    private String referralCode;
}
