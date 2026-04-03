package az.ingress.aichatbot.client;

import lombok.Data;

@Data
public class PersonProfileResponse {
    private String id;
    private String name;
    private CompanyDto workPlace;
    private String mainLanguageVId;
    private String position;
    private String description;
    private String image;
    private String linkedinUrl;
    private String type;
}
