package az.ingress.aichatbot;

import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(exclude = QdrantVectorStoreAutoConfiguration.class)
@EnableAsync
@EnableScheduling
@EnableFeignClients
public class AiChatBotApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiChatBotApplication.class, args);
    }

}
