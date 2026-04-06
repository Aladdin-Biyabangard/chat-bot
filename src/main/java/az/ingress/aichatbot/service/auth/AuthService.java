package az.ingress.aichatbot.service.auth;

import az.ingress.aichatbot.dao.entity.PasswordResetTokenEntity;
import az.ingress.aichatbot.dao.entity.RefreshTokenEntity;
import az.ingress.aichatbot.dao.entity.Role;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.entity.UserRoleEntity;
import az.ingress.aichatbot.dao.repository.PasswordResetTokenRepository;
import az.ingress.aichatbot.dao.repository.RefreshTokenRepository;
import az.ingress.aichatbot.dao.repository.UserRepository;
import az.ingress.aichatbot.dao.repository.UserRoleRepository;
import az.ingress.aichatbot.exceptions.AlreadyExistsException;
import az.ingress.aichatbot.exceptions.ExpiredRefreshTokenException;
import az.ingress.aichatbot.exceptions.NotFoundException;
import az.ingress.aichatbot.exceptions.UnauthorizedException;
import az.ingress.aichatbot.model.auth.AuthRequestDto;
import az.ingress.aichatbot.model.auth.AuthResponseDto;
import az.ingress.aichatbot.model.auth.LoginResponse;
import az.ingress.aichatbot.model.auth.OtpPurpose;
import az.ingress.aichatbot.model.auth.OtpRequest;
import az.ingress.aichatbot.model.auth.RegisterRequest;
import az.ingress.aichatbot.model.auth.ResendOtpRequest;
import az.ingress.aichatbot.model.auth.ResetPasswordRequest;
import az.ingress.aichatbot.service.otp.OtpService;
import az.ingress.aichatbot.service.referal.ReferalProgramService;
import az.ingress.aichatbot.service.referal.UserReferalProgramService;
import az.ingress.aichatbot.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

import static az.ingress.aichatbot.dao.entity.EntityStatus.ACTIVE;
import static az.ingress.aichatbot.dao.entity.EntityStatus.PENDING;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.ALREADY_EXISTS;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.EXPIRED_REFRESH_TOKEN_EXCEPTION;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.INVALID_CREDENTIALS;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;
import static java.time.LocalDateTime.now;

@Service
@Slf4j
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthService {

    UserRepository userRepository;
    UserRoleRepository userRoleRepository;
    PasswordEncoder passwordEncoder;
    OtpService otpService;
    AuthenticationManager authenticationManager;
    JwtUtil jwtUtil;
    RefreshTokenRepository refreshTokenRepository;
    PasswordResetTokenRepository passwordResetTokenRepository;
    private final UserReferalProgramService userReferalProgramService;
    private final ReferalProgramService referalProgramService;

    @NonFinal
    @Value("${security.jwtProperties.refresh-token-validity-in-days}")
    long refreshTokenValidityInDays;

    @NonFinal
    @Value("${security.jwtProperties.password-reset-expiration-in-minutes}")
    long passwordResetExpirationInMinutes;
    private static final String USER = "User";

    @Transactional
    public LoginResponse login(AuthRequestDto authRequest, HttpServletRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(authRequest.getEmail(), authRequest.getPassword()));
        } catch (BadCredentialsException e) {
            throw new UnauthorizedException(
                    INVALID_CREDENTIALS.getCode(),
                    INVALID_CREDENTIALS.getMessage());
        }

        var user = (UserEntity) authentication.getPrincipal();

        // Check if user is PENDING (employee created by director, needs activation)
        if (user.getStatus() == PENDING) {
            otpService.sendOtp(user.getEmail(), user.getFirstName(), OtpPurpose.ACCOUNT_ACTIVATION);
            log.info("Account activation required for PENDING user: {}, OTP sent", user.getEmail());

            return LoginResponse.builder()
                    .status("REQUIRES_ACTIVATION")
                    .email(user.getEmail())
                    .id(user.getId())
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .role(extractRoleNames(user))
                    .build();
        }
        // Active user — complete login immediately
        user.setLastLogin(now());
        userRepository.save(user);
        userReferalProgramService.completeReferral(user);
        return buildLoginSuccessResponse(user);
    }

    @Transactional
    public void register(RegisterRequest request, String ref, String program) {
        validatePasswordMatch(request.getPassword(), request.getPasswordConfirm());
        var defaultRole = findOrCreateRole(Role.USER);

        var existingUser = userRepository.findByEmail(request.getEmail());
        UserEntity lastUser = null;
        if (existingUser.isPresent()) {
            UserEntity user = existingUser.get();

            if (user.getStatus() == ACTIVE) {
                throw new AlreadyExistsException(ALREADY_EXISTS.getCode(),
                        ALREADY_EXISTS.formatMessage(USER, request.getEmail()));
            }

            // User exists but is NOT ACTIVE (e.g. PENDING) — update existing record
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            user.setStatus(PENDING);
            if (!user.getRoles().contains(defaultRole)) {
                user.getRoles().clear();
                user.getRoles().add(defaultRole);
            }
            UserEntity save = userRepository.save(user);
            lastUser = save;
            otpService.sendOtp(user.getEmail(), user.getFirstName(), OtpPurpose.ACCOUNT_ACTIVATION);
        } else {
            // No user exists — create new record
            var newUser = buildNewUser(request, defaultRole);
            UserEntity save = userRepository.save(newUser);
            lastUser = save;
            otpService.sendOtp(newUser.getEmail(), newUser.getFirstName(), OtpPurpose.ACCOUNT_ACTIVATION);
        }
        if (ref != null && !ref.isBlank()) {
            userReferalProgramService.handleReferral(lastUser, ref, program);
        }
    }

    public void validateReferralCode(String ref) {
        userReferalProgramService.validateReferralCodeForSignup(ref);
    }

    @Transactional
    public void resendOtp(ResendOtpRequest request) {
        String email = request.getEmail();
        OtpPurpose purpose = request.getPurpose();

        // Determine the recipient name based on purpose
        String recipientName = "User";
        if (purpose == OtpPurpose.ACCOUNT_ACTIVATION) {
            var user = userRepository.findByEmailAndStatus(email, PENDING)
                    .orElseThrow(() -> new NotFoundException(NOT_FOUND.formatCode(USER),
                            NOT_FOUND.formatMessage(USER, email)));
            recipientName = user.getFirstName();
        } else if (purpose == OtpPurpose.PASSWORD_RESET) {
            var user = findActiveUserByEmail(email);
            recipientName = user.getFirstName();
        }
        // For EMAIL_CHANGE, we don't need user lookup — the email is the new one

        otpService.sendOtp(email, recipientName, purpose);
        log.info("OTP resent to {} for purpose {}", email, purpose);
    }

    @Transactional
    public AuthResponseDto refreshAccessToken(String refreshTokenValue) {
        // First, look up the token regardless of revocation status
        var refreshTokenEntity = refreshTokenRepository.findByToken(refreshTokenValue)
                .orElseThrow(() -> new ExpiredRefreshTokenException(
                        EXPIRED_REFRESH_TOKEN_EXCEPTION.getCode(),
                        "Refresh token not found"));

        // REUSE DETECTION: If token was already revoked, this is suspicious
        // Someone may have stolen the token — revoke ALL tokens for this user
        if (refreshTokenEntity.isRevoked()) {
            log.warn("Refresh token reuse detected for user ID: {}. Revoking all tokens.",
                    refreshTokenEntity.getUser().getId());
            refreshTokenRepository.revokeAllByUserId(refreshTokenEntity.getUser().getId());
            throw new ExpiredRefreshTokenException(
                    EXPIRED_REFRESH_TOKEN_EXCEPTION.getCode(),
                    "Refresh token has been revoked. All sessions invalidated for security.");
        }

        // Check expiration
        if (refreshTokenEntity.getExpiresAt().isBefore(now())) {
            refreshTokenEntity.setRevoked(true);
            refreshTokenRepository.save(refreshTokenEntity);
            throw new ExpiredRefreshTokenException(
                    EXPIRED_REFRESH_TOKEN_EXCEPTION.getCode(),
                    "Refresh token expired");
        }

        // TOKEN ROTATION: Revoke the old token
        refreshTokenEntity.setRevoked(true);
        refreshTokenRepository.save(refreshTokenEntity);

        // Fetch user fully (prevent LazyInitializationException)
        String email = refreshTokenEntity.getUser().getEmail();
        UserEntity user = userRepository.findByEmailAndStatus(email, ACTIVE)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND.formatCode(USER),
                        NOT_FOUND.formatMessage(USER, email)));

        // Issue new tokens (new refresh token + new access token)
        return buildAuthResponse(user);
    }

    @Transactional
    public void logout(String refreshTokenValue) {
        refreshTokenRepository.findByToken(refreshTokenValue)
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                    log.info("Refresh token revoked for user: {}", token.getUser().getEmail());
                });
    }

    @Transactional
    public AuthResponseDto verifyOtpAndGenerateToken(OtpRequest request) {
        var user = userRepository.findByEmailAndStatus(request.getEmail(), PENDING)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND.formatCode(USER),
                        NOT_FOUND.formatMessage(USER, request.getEmail())));

        otpService.verifyOtp(request.getEmail(), request.getOtpCode(), OtpPurpose.ACCOUNT_ACTIVATION);
        user.setStatus(ACTIVE);
        userRepository.save(user);

        return buildAuthResponse(user);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        // Verify that the OTP step was completed — a verified token must exist for this email
        passwordResetTokenRepository.findByEmailAndVerifiedTrue(request.getEmail())
                .filter(t -> !t.getExpirationTime().isBefore(now()))
                .orElseThrow(() -> new NotFoundException(NOT_FOUND.getCode(),
                        "No verified reset token found. Please complete the verification step first."));

        var user = findActiveUserByEmail(request.getEmail());
        validatePasswordMatch(request.getNewPassword(), request.getRetryPassword());
        updateUserPassword(user, request.getNewPassword());

        // Clean up all reset tokens for this email after successful password reset
        passwordResetTokenRepository.deleteAllByEmail(request.getEmail());
    }

    @Transactional
    public void requestPasswordReset(String email) {
        var user = findActiveUserByEmail(email);
        var code = otpService.generateAndSaveOtp(email, OtpPurpose.PASSWORD_RESET);
        var passwordResetToken = PasswordResetTokenEntity.builder()
                .code(code)
                .email(email)
                .expirationTime(now().plusMinutes(passwordResetExpirationInMinutes))
                .build();
        passwordResetTokenRepository.save(passwordResetToken);
        otpService.sendOtp(email, user.getFirstName(), OtpPurpose.PASSWORD_RESET);
    }

    private void updateUserPassword(UserEntity user, String newPassword) {
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    private void validatePasswordMatch(String password, String confirmPassword) {
        if (password == null || !password.equals(confirmPassword)) {
            throw new IllegalArgumentException("PASSWORD_MISMATCH");
        }
    }

    private LoginResponse buildLoginSuccessResponse(UserEntity user) {
        RefreshTokenEntity refreshToken = createAndSaveRefreshToken(user);
        return LoginResponse.builder()
                .status("SUCCESS")
                .accessToken(jwtUtil.createToken(user))
                .refreshToken(refreshToken.getToken())
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(extractRoleNames(user))
                .email(user.getEmail())
                .build();
    }

    public AuthResponseDto buildAuthResponse(UserEntity user) {
        RefreshTokenEntity refreshToken = createAndSaveRefreshToken(user);
        return AuthResponseDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .accessToken(jwtUtil.createToken(user))
                .refreshToken(refreshToken.getToken())
                .role(extractRoleNames(user))
                .build();
    }

    public RefreshTokenEntity createAndSaveRefreshToken(UserEntity user) {
        RefreshTokenEntity refreshToken = RefreshTokenEntity.builder()
                .user(user)
                .expiresAt(now().plusDays(refreshTokenValidityInDays))
                .build();
        return refreshTokenRepository.save(refreshToken);
    }

    public UserRoleEntity findOrCreateRole(Role role) {
        var existingRole = userRoleRepository.findByName(role);
        if (existingRole.isPresent()) {
            return existingRole.get();
        }
        UserRoleEntity newRole = UserRoleEntity.builder().name(role).build();
        return userRoleRepository.save(newRole);
    }

    public List<String> extractRoleNames(UserEntity user) {
        return user.getRoles().stream()
                .map(role -> role.getName().toString())
                .toList();
    }


    private UserEntity findActiveUserByEmail(String email) {
        return userRepository.findByEmailAndStatus(email, ACTIVE)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND.formatCode(USER),
                        NOT_FOUND.formatMessage(USER, email)));
    }

    public UserEntity buildNewUser(RegisterRequest request, UserRoleEntity userRole) {
        return UserEntity.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .status(PENDING)
                .password(passwordEncoder.encode(request.getPassword()))
                .roles(List.of(userRole))
                .build();
    }
}
