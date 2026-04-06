package az.ingress.aichatbot.service.otp;

import az.ingress.aichatbot.dao.entity.OtpEntity;
import az.ingress.aichatbot.dao.repository.OtpRepository;
import az.ingress.aichatbot.exceptions.NotFoundException;
import az.ingress.aichatbot.model.auth.OtpPurpose;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Map;
import java.util.Optional;

import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;
import static java.time.LocalDateTime.now;


@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OtpService {

    OtpRepository otpRepository;
    CustomEmailService customEmailService;

    private static final String OTP = "Otp";
    private static final int OTP_EXPIRATION_MINUTES = 5;
    private static final int MAX_RETRY_COUNT = 5;

    // ===================== Send OTP =====================

    /**
     * Sends an OTP to the given email for the specified purpose.
     * If a valid unused OTP already exists and retry limit is not exceeded, resends the same code.
     * Otherwise, generates a new OTP.
     */
    @Transactional
    @Async("notificationExecutor")
    public void sendOtp(String email, String recipientName, OtpPurpose purpose) {
        Optional<OtpEntity> existingOtp = otpRepository
                .findFirstByEmailAndPurposeAndUsedFalseOrderByCreatedAtDesc(email, purpose);

        if (existingOtp.isPresent()) {
            OtpEntity otpEntity = existingOtp.get();

            // If OTP is still valid and retry limit not exceeded → resend same code
            if (otpEntity.getExpirationTime().isAfter(now()) && otpEntity.getRetryCount() < MAX_RETRY_COUNT) {
                otpEntity.setRetryCount(otpEntity.getRetryCount() + 1);
                otpEntity.setLastSentTime(now());
                otpRepository.save(otpEntity);
                customEmailService.send(buildEmail(
                        email,
                        recipientName,
                        otpEntity.getCode().toString(),
                        purpose,
                        true,
                        otpEntity.getRetryCount()));
                log.info("OTP resent to {} for purpose {}, retry #{}", email, purpose, otpEntity.getRetryCount());
                return;
            }

            // If expired or limit exceeded → invalidate old OTP
            otpEntity.setUsed(true);
            otpRepository.save(otpEntity);
        }

        // Generate and send new OTP
        String code = generateAndSaveOtp(email, purpose);
        customEmailService.send(buildEmail(email, recipientName, code, purpose, false, 0));
        log.info("New OTP sent to {} for purpose {}", email, purpose);
    }

    // ===================== Verify OTP =====================

    /**
     * Verifies the OTP code for the given email and purpose.
     * Marks the OTP as used on success.
     */
    @Transactional
    public void verifyOtp(String email, Integer code, OtpPurpose purpose) {
        OtpEntity otpEntity = otpRepository
                .findByCodeAndEmailAndPurposeAndUsedFalse(code, email, purpose)
                .orElseThrow(() -> new NotFoundException(
                        NOT_FOUND.formatCode(OTP),
                        NOT_FOUND.formatMessage(OTP, code)));

        if (otpEntity.getExpirationTime().isBefore(now())) {
            throw new IllegalArgumentException("OTP_EXPIRED");
        }

        otpEntity.setUsed(true);
        otpRepository.save(otpEntity);
        log.info("OTP verified for {} with purpose {}", email, purpose);
    }

    // ===================== Generate OTP =====================

    /**
     * Generates a 6-digit OTP, saves it to the database, and returns the code as a String.
     */
    public String generateAndSaveOtp(String email, OtpPurpose purpose) {
        SecureRandom random = new SecureRandom();
        int code = 100_000 + random.nextInt(900_000);
        OtpEntity otpEntity = OtpEntity.builder()
                .email(email)
                .code(code)
                .purpose(purpose)
                .expirationTime(now().plusMinutes(OTP_EXPIRATION_MINUTES))
                .retryCount(1)
                .lastSentTime(now())
                .used(false)
                .build();
        otpRepository.save(otpEntity);
        return String.valueOf(code);
    }

    // ===================== Email Building =====================

    private EmailDto buildEmail(
            String toEmail,
            String recipientName,
            String code,
            OtpPurpose purpose,
            boolean resent,
            int retryNumber) {
        String subject = resolveSubject(purpose);
        if (resent && retryNumber > 0) {
            // Distinct subject helps clients (e.g. Gmail) show each resend instead of collapsing duplicates.
            subject = subject + " (resent #" + retryNumber + ")";
        }
        EmailTemplate template = resolveTemplate(purpose);

        return EmailDto.builder()
                .to(toEmail)
                .subject(subject)
                .variables(Map.of(
                        "activationPin", code,
                        "fullName", recipientName != null ? recipientName : "User"))
                .template(template)
                .build();
    }

    private String resolveSubject(OtpPurpose purpose) {
        return switch (purpose) {
            case ACCOUNT_ACTIVATION -> "Account activation";
            case PASSWORD_RESET -> "Password Reset Verification";
            case EMAIL_CHANGE -> "Email Change Verification";
        };
    }

    private EmailTemplate resolveTemplate(OtpPurpose purpose) {
        return switch (purpose) {
            case ACCOUNT_ACTIVATION, EMAIL_CHANGE -> EmailTemplate.ACCOUNT_ACTIVATION;
            case PASSWORD_RESET -> EmailTemplate.PASSWORD_RESET;
        };
    }
}
