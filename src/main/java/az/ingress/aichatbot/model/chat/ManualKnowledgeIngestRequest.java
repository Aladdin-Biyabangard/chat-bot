package az.ingress.aichatbot.model.chat;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ManualKnowledgeIngestRequest {

    private List<ManualKnowledgeItem> items;
}
