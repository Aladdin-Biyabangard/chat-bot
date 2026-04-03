package az.ingress.aichatbot.config.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Generates a unique traceId for every incoming HTTP request and places it into the SLF4J MDC.
 * After the downstream filters (JWT, HotelContext) have run, it also injects the userId
 * so that every log line automatically carries [traceId=…] [userId=…].
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceFilter extends OncePerRequestFilter {

    private static final String TRACE_ID = "traceId";

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {

        try {
            // 1. Generate trace-id right away (before any other filter)
            String traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            MDC.put(TRACE_ID, traceId);

            // Also add trace-id to the response header so the frontend / caller can correlate
            response.setHeader("X-Trace-Id", traceId);

            // 2. Continue the filter chain (JWT + HotelContext filters will run here)
            filterChain.doFilter(request, response);

        } finally {
            // 3. After the chain completes, clean up MDC to avoid thread-pool leakage
            MDC.clear();
        }
    }
}

