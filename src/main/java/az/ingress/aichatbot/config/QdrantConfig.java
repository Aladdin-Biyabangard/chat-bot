package az.ingress.aichatbot.config;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import org.springframework.ai.embedding.BatchingStrategy;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class QdrantConfig {

    @Bean
    public QdrantClient qdrantClient(
            @Value("${qdrant.host:localhost}") String qdrantHost,
            @Value("${qdrant.grpc.port:6334}") int qdrantGrpcPort) {
        QdrantGrpcClient.Builder grpcClientBuilder =
                QdrantGrpcClient.newBuilder(
                        qdrantHost,
                        qdrantGrpcPort,
                        false);
        return new QdrantClient(grpcClientBuilder.build());
    }

    @Bean
    public VectorStore vectorStore(QdrantClient qdrantClient, EmbeddingModel embeddingModel, BatchingStrategy customTokenCountBatchingStrategy) {
        return QdrantVectorStore.builder(qdrantClient, embeddingModel)
                .collectionName("my_store")     // Optional: defaults to "vector_store"
                .initializeSchema(true)                  // Optional: defaults to false
                .batchingStrategy(customTokenCountBatchingStrategy) // Optional: defaults to TokenCountBatchingStrategy
                .build();
    }

    @Bean
    public EmbeddingModel embeddingModel(@Value("${openai.api.key:}") String openAiApiKey) {
        return new OpenAiEmbeddingModel(OpenAiApi.builder()
                .apiKey(openAiApiKey)
                .build());
    }
}
