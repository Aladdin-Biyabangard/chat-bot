package az.ingress.aichatbot.util;

import az.ingress.aichatbot.dao.entity.UserEntity;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Slf4j
@Component
@PropertySource("classpath:application.yml")
@RequiredArgsConstructor
public class JwtUtil {

    @Value("${security.jwtProperties.secret}")
    private String secret_key;
    @Value("${security.jwtProperties.token-validity-in-seconds}")
    private long accessTokenValidityInSeconds;

    private static Key key;
    private static final String TOKEN_TYPE_CLAIM = "token_type";
    private static final String ACCESS_TOKEN_TYPE = "access";
    private static final String TWO_FACTOR_TEMP_TOKEN_TYPE = "2fa_temp";

    public Key initializeKey() {
        if (key != null) {
            return key;
        }

        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secret_key);
        } catch (IllegalArgumentException e) {
            keyBytes = secret_key.getBytes(StandardCharsets.UTF_8);
        }

        if (keyBytes.length < 64) {
            throw new IllegalArgumentException(
                    "JWT Secret key is too short for HS512, must be at least 512 bits"
            );
        }
        key = Keys.hmacShaKeyFor(keyBytes);
        return key;
    }


    public String createToken(UserEntity user) {
        List<String> roles = user.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        Map<String, Object> claimsMap = new HashMap<>();
        claimsMap.put("authorities", roles);
        claimsMap.put("user_id", user.getId());
        claimsMap.put(TOKEN_TYPE_CLAIM, ACCESS_TOKEN_TYPE);

        return createToken(user.getEmail(), claimsMap, accessTokenValidityInSeconds);
    }


    public String resolveToken(HttpServletRequest request) {

        String TOKEN_HEADER = "Authorization";
        String bearerToken = request.getHeader(TOKEN_HEADER);
        String TOKEN_PREFIX = "Bearer ";
        if (bearerToken != null && bearerToken.startsWith(TOKEN_PREFIX)) {
            return bearerToken.substring(TOKEN_PREFIX.length());
        }
        return null;
    }

    public boolean isTokenValid(String token, UserEntity user) {
        try {
            final String userEmail = extractEmail(token);
            if (userEmail == null) {
                log.debug("Token validation failed: email is null");
                return false;
            }
            String tokenType = extractTokenType(token);
            if (tokenType != null && !ACCESS_TOKEN_TYPE.equals(tokenType)) {
                log.debug("Token validation failed: token type is not access ({})", tokenType);
                return false;
            }
            boolean emailMatches = userEmail.equals(user.getEmail());
            boolean notExpired = !isTokenExpired(token);

            if (!emailMatches) {
                log.debug("Token validation failed: email mismatch. Token email: {}, User email: {}", userEmail, user.getEmail());
            }
            if (!notExpired) {
                Date expiration = extractExpiration(token);
                log.debug("Token validation failed: token expired. Expiration: {}, Current time: {}", expiration, new Date());
            }

            return emailMatches && notExpired;
        } catch (ExpiredJwtException e) {
            Date expiration = e.getClaims().getExpiration();
            log.debug("Token validation failed: token expired. Expiration: {}, Current time: {}", expiration, new Date());
            return false;
        } catch (Exception e) {
            log.debug("Token validation failed: {}", e.getMessage());
            return false;
        }
    }

    private boolean isTokenExpired(String token) {
        try {
            Date expiration = extractExpiration(token);
            return expiration.before(new Date());
        } catch (ExpiredJwtException e) {
            return true;
        } catch (Exception e) {
            log.debug("Error checking token expiration: {}", e.getMessage());
            return true; // If we can't parse expiration, consider it expired
        }
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public String extractEmail(String token) {
        try {
            return extractClaim(token, Claims::getSubject);
        } catch (ExpiredJwtException e) {
            // Even if expired, we can extract email from claims
            return e.getClaims().getSubject();
        } catch (Exception e) {
            log.debug("Error extracting email from token: {}", e.getMessage());
            return null;
        }
    }

    private Claims extractAllClaims(String token) {
        try {
            return Jwts
                    .parserBuilder()
                    .setSigningKey(initializeKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            // Return claims even for expired tokens
            return e.getClaims();
        }
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimResolver) {
        final Claims claims = extractAllClaims(token);
        return claimResolver.apply(claims);
    }

    public String extractTokenType(String token) {
        try {
            Claims claims = extractAllClaims(token);
            Object tokenTypeObj = claims.get(TOKEN_TYPE_CLAIM);
            return tokenTypeObj != null ? tokenTypeObj.toString() : null;
        } catch (Exception e) {
            log.debug("Error extracting token_type from token: {}", e.getMessage());
            return null;
        }
    }

    private String createToken(String subject, Map<String, Object> claimsMap, long validityInSeconds) {
        key = initializeKey();
        Date tokenCreateTime = new Date();
        Date tokenValidity = new Date(tokenCreateTime.getTime() + (validityInSeconds * 1000));
        final JwtBuilder jwtBuilder = Jwts.builder()
                .setSubject(subject)
                .setIssuedAt(new Date())
                .setExpiration(tokenValidity)
                .addClaims(claimsMap)
                .signWith(key, SignatureAlgorithm.HS512);
        return jwtBuilder.compact();
    }

}
