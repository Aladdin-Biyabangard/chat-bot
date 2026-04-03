package az.ingress.aichatbot.config.security;


import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.util.JwtUtil;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService customUserDetailsService;


    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {

        final String jwtToken = jwtUtil.resolveToken(request);
        if (jwtToken == null) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            final String userEmail = jwtUtil.extractEmail(jwtToken);
            if (userEmail == null) {
                log.warn("Failed to extract email from JWT token - token may be malformed or invalid");
                filterChain.doFilter(request, response);
                return;
            }

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                try {
                    UserEntity user = (UserEntity) customUserDetailsService.loadUserByUsername(userEmail);
                    if (jwtUtil.isTokenValid(jwtToken, user)) {
                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                user,
                                null,
                                user.getAuthorities()
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);

                        // Put userId into MDC so every log line within this request carries it
                        MDC.put("userId", String.valueOf(user.getId()));

                        log.debug("Successfully authenticated user: {}", userEmail);
                    } else {
                        log.warn("Invalid JWT token for user: {} - Token may be expired or email mismatch. Check debug logs for details.", userEmail);
                    }
                } catch (Exception e) {
                    log.warn("Error loading user for email {}: {}", userEmail, e.getMessage());
                }
            }
        } catch (ExpiredJwtException e) {
            log.warn("JWT token expired for user: {} - Expiration: {}",
                    e.getClaims().getSubject(), e.getClaims().getExpiration());
        } catch (Exception e) {
            log.error("Error processing JWT token: {} - Exception type: {}",
                    e.getMessage(), e.getClass().getSimpleName());
            // Don't set authentication, let Spring Security handle it
            // The request will be rejected if endpoint requires authentication
        }

        filterChain.doFilter(request, response);

    }
}
