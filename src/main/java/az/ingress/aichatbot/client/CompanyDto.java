package az.ingress.aichatbot.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDto {

    private String id;
    private String image;
    private String name;
    private List<String> searchKeys;
    private List<String> tags;
    private String type;
}
