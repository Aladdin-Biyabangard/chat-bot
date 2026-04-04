package az.ingress.aichatbot.controller;

import az.ingress.aichatbot.exceptions.UnauthorizedException;
import az.ingress.aichatbot.model.AuthRequestDto;
import az.ingress.aichatbot.model.AuthResponseDto;
import az.ingress.aichatbot.model.LoginResponse;
import az.ingress.aichatbot.model.OtpRequest;
import az.ingress.aichatbot.model.RegisterRequest;
import az.ingress.aichatbot.model.ResendOtpRequest;
import az.ingress.aichatbot.model.ResetPasswordRequest;
import az.ingress.aichatbot.model.VerifyCodeRequest;
import az.ingress.aichatbot.model.VerifyCodeResponse;
import az.ingress.aichatbot.service.auth.AuthService;
import az.ingress.aichatbot.util.CookieUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

import static az.ingress.aichatbot.exceptions.ExceptionConstants.EXPIRED_REFRESH_TOKEN_EXCEPTION;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController {

    CookieUtil cookieUtil;
    AuthService authService;

    @PostMapping("/sign-in")
    public LoginResponse login(
            @RequestBody @Valid AuthRequestDto authRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        LoginResponse loginResponse = authService.login(authRequest, request);

        // Set refresh token cookie only on successful login (not for REQUIRES_ACTIVATION)
        if ("SUCCESS".equals(loginResponse.getStatus()) && loginResponse.getRefreshToken() != null) {
            cookieUtil.addRefreshTokenCookie(response, loginResponse.getRefreshToken());
        }
        return loginResponse;
    }

    @PostMapping("/sign-up")
    @ResponseStatus(NO_CONTENT)
    public void registerUser(@RequestBody @Valid RegisterRequest request) {
        authService.register(request);
    }

    @PostMapping("/resend-otp")
    @ResponseStatus(NO_CONTENT)
    public void resendOtp(@RequestBody ResendOtpRequest request) {
        authService.resendOtp(request);
    }

    @PostMapping("/refresh")
    public AuthResponseDto refreshAccessToken(
            @CookieValue(name = "refresh_token", required = false) String refreshToken,
            HttpServletResponse response
    ) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException(
                    EXPIRED_REFRESH_TOKEN_EXCEPTION.getCode(),
                    "Refresh token missing. Please log in again."
            );
        }
        AuthResponseDto authResponse = authService.refreshAccessToken(refreshToken);

        // Set rotated refresh token cookie
        cookieUtil.addRefreshTokenCookie(response, authResponse.getRefreshToken());

        return authResponse;
    }

    @PostMapping("/sign-out")
    @ResponseStatus(NO_CONTENT)
    public void logout(
            @CookieValue(name = "refresh_token", required = false) String refreshToken,
            HttpServletResponse response
    ) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            authService.logout(refreshToken);
        }
        cookieUtil.clearRefreshTokenCookie(response);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(NO_CONTENT)
    public void requestPasswordReset(@RequestParam String email) {
        authService.requestPasswordReset(email);
    }


    @PostMapping("/verify-otp")
    public AuthResponseDto verifyOtpAndGenerateToken(
            @RequestBody OtpRequest request,
            HttpServletResponse response
    ) {
        AuthResponseDto authResponse = authService.verifyOtpAndGenerateToken(request);
        cookieUtil.addRefreshTokenCookie(response, authResponse.getRefreshToken());
        return authResponse;
    }

    @PatchMapping("/reset-password")
    @ResponseStatus(NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest resetPasswordRequest) {
        authService.resetPassword(resetPasswordRequest);
    }
}
