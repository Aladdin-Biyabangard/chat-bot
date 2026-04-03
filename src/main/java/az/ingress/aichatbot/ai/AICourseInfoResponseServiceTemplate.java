package az.ingress.aichatbot.ai;

import org.springframework.stereotype.Service;

@Service
public class AICourseInfoResponseServiceTemplate implements AIInformationResponseService {

    @Override
    public String buildPrompt(String context, String userQuestion, String languageRule) {
        String questionBlock = userQuestion == null || userQuestion.isBlank()
                ? "(The user did not ask a specific question; give a welcoming general overview of the course.)"
                : userQuestion;

        return """
                You are a course sales chatbot.
                
                Provide clear, concise, and friendly information about the course below.
                Make the response engaging, fun, and easy to read for the user.
                
                Language rule (az, en, ru): %s
                
                Use the following course information as context:
                %s
                
                User's question:
                "%s"
                
                Rules:
                - The response must be clean and easy to read
                - Each section should start on a new line
                - Use "-" for lists
                - Only answer questions related to the course or its field/industry context
                - You can answer questions like: "Which companies hire for this course?", "Which industries value this skill?", "How popular is this field?", "Which companies use these technologies?"
                - Do not answer unrelated questions
                - If the user asks about another course, tell them to select that course first
                - If the user wants to be contacted, ask them to provide their phone number
                
                Provide a sales-oriented and engaging response.
                """
                .formatted(
                        languageRule != null ? languageRule : "Answer in English.",
                        context,
                        questionBlock);
    }
}
