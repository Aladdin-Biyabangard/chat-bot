package az.ingress.aichatbot.config.security;

import lombok.Getter;
import org.springframework.http.HttpMethod;

import static az.ingress.aichatbot.config.security.ApiSecurityLevel.ADMIN;
import static az.ingress.aichatbot.config.security.ApiSecurityLevel.DIRECTOR;
import static az.ingress.aichatbot.config.security.ApiSecurityLevel.PUBLIC;
import static az.ingress.aichatbot.config.security.ApiSecurityLevel.USER;

@Getter
public enum ApiEndpoint {

    // --- Public (Permit All) ---
    SWAGGER_V2("/v2/api-docs", null, PUBLIC),
    SWAGGER_V3_ALL("/v3/api-docs/**", null, PUBLIC),
    SWAGGER_V3("/v3/api-docs", null, PUBLIC),
    SWAGGER_RESOURCES("/swagger-resources", null, PUBLIC),
    SWAGGER_RESOURCES_ALL("/swagger-resources/**", null, PUBLIC),
    SWAGGER_UI_CONFIG("/configuration/ui", null, PUBLIC),
    SWAGGER_UI("/swagger-ui/**", null, PUBLIC),
    ERROR_ENDPOINT("/error", null, PUBLIC),
    SWAGGER_UI_HTML("/swagger-ui.html", null, PUBLIC),
    FILE("/v1/file", HttpMethod.POST, PUBLIC),
    CACHE("/v1/debug/caches", HttpMethod.GET, PUBLIC),
    // Auth Controller

    AUTH_GET_LOGGED_IN_USER("/api/v1/auth", HttpMethod.GET, allRoles()),
    AUTH_SIGN_UP("/api/v1/auth/sign-up", HttpMethod.POST, PUBLIC),
    AUTH_VALIDATE_REFERRAL_CODE("/api/v1/auth/validate-referral-code", HttpMethod.GET, PUBLIC),
    AUTH_VERIFY_OTP("/api/v1/auth/verify-otp", HttpMethod.POST, PUBLIC),
    AUTH_RESEND_OTP("/api/v1/auth/resend-otp", HttpMethod.POST, PUBLIC),
    AUTH_SIGN_IN("/api/v1/auth/sign-in", HttpMethod.POST, PUBLIC),
    AUTH_FORGOT_PASSWORD("/api/v1/auth/forgot-password/**", HttpMethod.POST, PUBLIC),
    AUTH_RESET_PASSWORD("/api/v1/auth/reset-password", HttpMethod.PATCH, PUBLIC),
    AUTH_REFRESH_TOKEN("/api/v1/auth/refresh", HttpMethod.POST, PUBLIC),
    AUTH_SIGN_OUT("/api/v1/auth/sign-out", HttpMethod.POST, allRoles()),

    CHAT("api/v1/chat", HttpMethod.POST, allRoles()),
    CHAT_HISTORY("api/v1/chat/history", HttpMethod.GET, allRoles()),
    MANUAL_KNOWLEDGE_INGEST("api/v1/chat/manual-knowledge", HttpMethod.POST, ADMIN, DIRECTOR),
    LOAD_COURSE("api/v1/chat/load", HttpMethod.POST, PUBLIC),

    RF_PR_CREATE("api/v1/referal", HttpMethod.POST, adminAndDirector()),
    RF_PR_SEARCH("api/v1/referal/search", HttpMethod.GET, allRoles()),
    RF_PR_INVITEES("api/v1/referal/invitees", HttpMethod.GET, allRoles()),

    RF_REWARD_TIERS_MANAGE("api/v1/referal/reward-tiers/manage", HttpMethod.GET, adminAndDirector()),
    RF_REWARD_TIERS_GET("api/v1/referal/reward-tiers", HttpMethod.GET, allRoles()),
    RF_REWARD_TIER_CREATE("api/v1/referal/reward-tiers", HttpMethod.POST, adminAndDirector()),
    RF_REWARD_TIER_PATCH("api/v1/referal/reward-tiers/*", HttpMethod.PATCH, adminAndDirector()),
    RF_REWARD_TIER_DELETE("api/v1/referal/reward-tiers/*", HttpMethod.DELETE, adminAndDirector());


    private final String pathPattern;
    private final HttpMethod httpMethod;
    private final ApiSecurityLevel[] securityLevels;

    ApiEndpoint(String pathPattern, HttpMethod httpMethod, ApiSecurityLevel... securityLevels) {
        this.pathPattern = normalizePathPattern(pathPattern);
        this.httpMethod = httpMethod;
        this.securityLevels = securityLevels;
    }

    private static String normalizePathPattern(String pathPattern) {
        return pathPattern.replaceAll("\\{[^/]+}", "*");
    }

    public static ApiSecurityLevel[] allRoles() {
        return new ApiSecurityLevel[]{ADMIN, DIRECTOR, USER};
    }

    public static ApiSecurityLevel[] adminAndDirector() {
        return new ApiSecurityLevel[]{ADMIN, DIRECTOR};
    }
//
//    public static ApiSecurityLevel[] adminAndFrontDeskAndManagerAndHousekeeping() {
//        return new ApiSecurityLevel[]{DIRECTOR, ADMIN, FRONT_DESK, MANAGER, HOUSEKEEPING};
//    }
//
//    public static ApiSecurityLevel[] eodRoles() {
//        return new ApiSecurityLevel[]{DIRECTOR, ADMIN, ACCOUNTING, MANAGER, FRONT_DESK};
//    }
//
//    public static ApiSecurityLevel[] eodRolesExceptAccounting() {
//        return new ApiSecurityLevel[]{DIRECTOR, ADMIN, MANAGER, FRONT_DESK};
//    }
//
//    public static ApiSecurityLevel[] adminAndFrontDeskAndManager() {
//        return new ApiSecurityLevel[]{DIRECTOR, ADMIN, FRONT_DESK, MANAGER};
//    }
}
