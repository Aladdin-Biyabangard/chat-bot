package az.ingress.aichatbot.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ManualKnowledgeIngestRequest {

    private List<ManualKnowledgeItem> items;
}
