package az.ingress.aichatbot.service.referral;

import az.ingress.aichatbot.client.openai.OpenAiApiClient;
import az.ingress.aichatbot.client.openai.OpenAiChatResponseParser;
import az.ingress.aichatbot.model.referral.ReferralSocialProofVerifyResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReferralSocialPostVerificationService {

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/jpg", "image/webp"
    );

    private final OpenAiApiClient openAiApiClient;
    private final OpenAiChatResponseParser openAiChatResponseParser;
    private final ObjectMapper objectMapper;

    @Value("${openai.model:gpt-4o-mini}")
    private String model;

    @Value("${referral.linkedin-verify.max-image-bytes:5242880}")
    private long maxImageBytes;

    public ReferralSocialProofVerifyResponse verifyProof(String programContext, String screenshotUrl)
            throws IOException, InterruptedException {

        if (programContext == null || programContext.isBlank()) {
            throw new IllegalArgumentException("programContext is required");
        }

        byte[] imageBytes = downloadScreenshotBytes(screenshotUrl);
        String contentType = detectContentType(imageBytes);
        validateImageBytes(imageBytes, contentType);

        String base64 = Base64.getEncoder().encodeToString(imageBytes);
        String dataUrl = "data:" + contentType + ";base64," + base64;

        String systemPrompt = """
                You are an intelligent social media screenshot verifier for the Ingress Academy program.
                
                Your task is to analyze the image and determine whether it is a valid social media post related to Ingress Academy.
                
                Supported platforms:
                - LinkedIn
                - Instagram
                - Facebook
                
                Be slightly lenient, but logical and consistent.
                
                ---
                
                VALIDATION RULES:
                
                1. isSocialMediaPost:
                - The image must clearly look like a social media post.
                - Accept recognizable UI elements from:
                  - LinkedIn (profile, like/comment/share, post layout)
                  - Instagram (username, caption, like/comment icons)
                  - Facebook (profile, reactions, comment/share UI)
                - If it does not resemble a social media post -> false.
                
                2. platform:
                - Detect which platform it is:
                  - "linkedin"
                  - "instagram"
                  - "facebook"
                  - "unknown"
                
                3. isIngressRelated:
                - The post must be related to Ingress Academy.
                - Accept:
                  - "Ingress Academy"
                  - hashtags like #IngressAcademy
                  - certificates with Ingress branding
                  - course/training completion mentioning Ingress
                - If no connection -> false.
                
                4. hasReferral (OPTIONAL SIGNAL):
                - Check if the post includes referral meaning:
                  - invite / devet et
                  - referral
                  - earn points / xal qazan
                  - bonus / reward
                  - bring friends / register others
                - If present -> true
                - If not -> false
                
                IMPORTANT:
                - A post CAN be approved without referral.
                - Referral is a strong positive signal, but NOT required.
                - If platform is unknown BUT still clearly a social media-style post, you may still approve.
                
                ---
                
                FINAL DECISION:
                
                approved = true IF:
                - isSocialMediaPost = true
                - isIngressRelated = true
                
                ---
                
                OUTPUT FORMAT (STRICT JSON ONLY):
                {
                  "isSocialMediaPost": boolean,
                  "platform": "linkedin" | "instagram" | "facebook" | "unknown",
                  "isIngressRelated": boolean,
                  "hasReferral": boolean,
                  "approved": boolean,
                  "reason": "short explanation"
                }
                """;

        String userText = """
                Referral program context (must all be satisfied for approval):
                %s

                Analyze the attached screenshot.
                """.formatted(programContext.strip());

        Map<String, Object> userMessage = Map.of(
                "role", "user",
                "content", List.of(
                        Map.of("type", "text", "text", userText),
                        Map.of("type", "image_url", "image_url", Map.of("url", dataUrl))
                )
        );

        Map<String, Object> payload = Map.of(
                "model", model,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        userMessage
                )
        );

        String requestJson;
        try {
            requestJson = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to build OpenAI request", e);
        }

        String responseBody = openAiApiClient.postChatCompletions(requestJson);
        String assistantJson = openAiChatResponseParser.extractAssistantContent(responseBody);

        boolean approved = false;
        String reason = "Could not parse AI response.";
        try {
            var node = objectMapper.readTree(assistantJson);
            if (node.hasNonNull("approved")) {
                approved = node.get("approved").asBoolean();
            }
            if (node.hasNonNull("reason")) {
                reason = node.get("reason").asText();
            }
        } catch (JsonProcessingException e) {
            log.warn("ActionLog.ReferralSocialPostVerificationService.verifyProof.PARSE_FAILED raw={}", assistantJson, e);
        }

        return ReferralSocialProofVerifyResponse.builder()
                .approved(approved)
                .reason(reason)
                .build();
    }

    private void validateImageBytes(byte[] bytes, String contentType) {
        if (!ALLOWED_IMAGE_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Only PNG, JPEG, or WebP images are allowed.");
        }
        if (bytes.length > maxImageBytes) {
            throw new IllegalArgumentException(
                    "Image too large. Maximum size is " + (maxImageBytes / 1024 / 1024) + " MB."
            );
        }
    }

    private byte[] downloadScreenshotBytes(String urlText) throws IOException {
        if (urlText == null || urlText.isBlank()) {
            throw new IllegalArgumentException("screenshotUrl is required");
        }
        URI uri = parseHttpUri(urlText.strip());
        try (InputStream inputStream = uri.toURL().openStream();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            long total = 0L;
            while ((read = inputStream.read(buffer)) != -1) {
                total += read;
                if (total > maxImageBytes) {
                    throw new IllegalArgumentException(
                            "Image too large. Maximum size is " + (maxImageBytes / 1024 / 1024) + " MB."
                    );
                }
                outputStream.write(buffer, 0, read);
            }
            return outputStream.toByteArray();
        }
    }

    private static URI parseHttpUri(String urlText) {
        try {
            URI uri = new URI(urlText);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new IllegalArgumentException("screenshotUrl must start with http:// or https://");
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("screenshotUrl is not a valid URL", e);
        }
    }

    private static String detectContentType(byte[] bytes) {
        if (bytes.length >= 8
                && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return "image/png";
        }
        if (bytes.length >= 2
                && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            return "image/jpeg";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        throw new IllegalArgumentException("Unrecognized image format in screenshot");
    }
}
