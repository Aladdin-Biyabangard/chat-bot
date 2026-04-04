package az.ingress.aichatbot.controller;

import az.ingress.aichatbot.ai.AIApplicationFormRequest;
import az.ingress.aichatbot.kafka.CourseSyncEvent;
import az.ingress.aichatbot.kafka.CourseSyncFromClient;
import az.ingress.aichatbot.model.ChatHistoryPageResponse;
import az.ingress.aichatbot.service.chat.AiApplicationFormResponder;
import az.ingress.aichatbot.service.chat.ChatHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@Slf4j
@RestController
@CrossOrigin(originPatterns = {
        "http://localhost:*",
        "http://127.0.0.1:*",
        "https://ingress.academy",
        "https://*.ingress.academy"
})
@RequestMapping("api/v1/chat")
@RequiredArgsConstructor
public class ChatBotController {

    private final AiApplicationFormResponder aiApplicationFormResponder;
    private final CourseSyncFromClient listener;
    private final ChatHistoryService chatHistoryService;

    @GetMapping("/history")
    public ChatHistoryPageResponse chatHistory(
            Authentication authentication,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long beforeId
    ) {
        return chatHistoryService.getHistoryPage(authentication, size, beforeId);
    }

    @PostMapping
    public String chatBot(@RequestBody AIApplicationFormRequest request) throws IOException, InterruptedException {
        return aiApplicationFormResponder.chatBot(request);
    }

    @PostMapping("/load")
    public void uploadCourseData(@RequestBody CourseSyncEvent courseSyncEvent) throws IOException, InterruptedException {
        listener.onCourseSync(courseSyncEvent);
    }

//    @PostMapping("/load")
//    public void addCourseData() throws IOException, InterruptedException {
//        simpleChat.initDataInBatches();
//    }

}
