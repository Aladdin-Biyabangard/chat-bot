package az.ingress.aichatbot;

import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication(exclude = QdrantVectorStoreAutoConfiguration.class)
@EnableAsync
@EnableFeignClients
public class AiChatBotApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiChatBotApplication.class, args);
    }

}
