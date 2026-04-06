package az.ingress.aichatbot.model.referal;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
public class ReferalProgramRequest {

    @NotBlank(message = "program id is required")
    private String program;

    private String highlight;

    private String title;

    private String subtitle;

    private double eachProgress;

    private String progressHint;

    private List<String> badges;

}
