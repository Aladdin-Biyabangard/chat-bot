package az.ingress.aichatbot.controller;

import az.ingress.aichatbot.ai.AIApplicationFormRequest;
import az.ingress.aichatbot.kafka.CourseSyncEvent;
import az.ingress.aichatbot.kafka.CourseSyncFromClient;
import az.ingress.aichatbot.model.chat.ChatHistoryPageResponse;
import az.ingress.aichatbot.model.referral.ReferralSocialProofRequest;
import az.ingress.aichatbot.model.referral.ReferralSocialProofVerifyResponse;
import az.ingress.aichatbot.service.chat.AiApplicationFormResponder;
import az.ingress.aichatbot.service.chat.ChatHistoryService;
import az.ingress.aichatbot.service.referral.ReferralSocialPostVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@Slf4j
@RestController
@RequestMapping("api/v1/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "Chat, history, course sync, social referral proof")
public class ChatBotController {

    private final AiApplicationFormResponder aiApplicationFormResponder;
    private final CourseSyncFromClient listener;
    private final ChatHistoryService chatHistoryService;
    private final ReferralSocialPostVerificationService referralSocialPostVerificationService;

    @GetMapping("/history")
    public ChatHistoryPageResponse chatHistory(
            @RequestParam String userId,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long beforeId
    ) {
        return chatHistoryService.getHistoryPage(userId, size, beforeId);
    }

    @PostMapping
    public String chatBot(@RequestBody AIApplicationFormRequest request) throws IOException, InterruptedException {
        return aiApplicationFormResponder.chatBot(request);
    }

    @PostMapping("/load")
    public void uploadCourseData(@RequestBody CourseSyncEvent courseSyncEvent) throws IOException, InterruptedException {
        listener.onCourseSync(courseSyncEvent);
    }

    @Operation(summary = "Verify social referral post screenshot (program context + image URL)")
    @PostMapping(value = "/post-proof", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ReferralSocialProofVerifyResponse socialProof(@RequestBody ReferralSocialProofRequest request)
            throws IOException, InterruptedException {
        return referralSocialPostVerificationService.verifyProof(
                request.programContext(),
                request.screenshotUrl()
        );
    }

//    @PostMapping("/load")
//    public void addCourseData() throws IOException, InterruptedException {
//        simpleChat.initDataInBatches();
//    }

}
