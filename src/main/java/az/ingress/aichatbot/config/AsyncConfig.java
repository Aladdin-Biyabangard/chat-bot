package az.ingress.aichatbot.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    /**
     * Yalnız istifadəçi sorğusu yolunda paralel prompt + chat history (qısa işlər).
     * Vector indeksləmə və ya kurs sync bu pool-da olmamalıdır — əks halda sorğular növbədə ilişir.
     */
    @Bean(name = "chatExecutor")
    public Executor chatExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(64);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("chat-");
        executor.initialize();
        return executor;
    }

    /**
     * Uzunmüddətli arxa fon: chat side-effect (DB + Qdrant), kurs sync, batch kontekst yaratma.
     */
    @Bean(name = "backgroundExecutor")
    public Executor backgroundExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(48);
        executor.setQueueCapacity(2000);
        executor.setThreadNamePrefix("bg-");
        executor.initialize();
        return executor;
    }

    /**
     * OTP/email kimi yüngül bildirişlər — ağır vector işindən ayrı növbə.
     */
    @Bean(name = "notificationExecutor")
    public Executor notificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("notify-");
        executor.initialize();
        return executor;
    }
}
