package az.ingress.aichatbot.client;

import lombok.Data;

import java.util.List;

@Data
public class SyllabusResponse {

    private String id;
    private String name;
    private Integer positionIndex;
    private String parentId;
    private List<SyllabusResponse> children;
}
