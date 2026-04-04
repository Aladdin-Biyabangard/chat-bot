package az.ingress.aichatbot.util;

import org.springframework.ai.document.Document;

import java.util.List;
import java.util.stream.Collectors;

public final class DocumentFormattedContentJoiner {

    private DocumentFormattedContentJoiner() {
    }

    public static String joinNewline(List<Document> docs) {
        if (docs == null || docs.isEmpty()) {
            return "";
        }
        return docs.stream()
                .map(Document::getFormattedContent)
                .collect(Collectors.joining("\n"));
    }
}
