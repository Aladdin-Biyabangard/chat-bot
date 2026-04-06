package az.ingress.aichatbot.service.referal;

import az.ingress.aichatbot.dao.entity.ReferalProgramEntity;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.entity.UserReferalProgramEntity;
import az.ingress.aichatbot.dao.repository.ReferalProgramCodeRepository;
import az.ingress.aichatbot.dao.repository.UserReferalProgramRepository;
import az.ingress.aichatbot.dao.repository.UserRepository;
import az.ingress.aichatbot.exceptions.ForbiddenException;
import az.ingress.aichatbot.exceptions.NotFoundException;
import az.ingress.aichatbot.model.referal.ReferalInviteeResponse;
import az.ingress.aichatbot.util.AuthHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static az.ingress.aichatbot.dao.entity.EntityStatus.ACTIVE;
import static az.ingress.aichatbot.dao.entity.EntityStatus.PENDING;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.FORBIDDEN;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class UserReferalProgramService {

    private static final String REFERRAL_CODE_ENTITY = "REFERRAL_CODE";
    private static final String REFERAL_PROGRAM = "Referal-program";

    private final ReferalProgramService referalProgramService;
    private final UserReferalProgramRepository userReferalProgramRepository;
    private final UserRepository userRepository;
    private final ReferalProgramCodeRepository referalProgramCodeRepository;
    private final AuthHelper authHelper;

    /**
     * Cari istifadəçinin verilmiş proqram və referal kodu ilə dəvət etdiyi istifadəçilər
     * (qeydiyyat tarixi və referal statusu ilə).
     */
    @Transactional(readOnly = true)
    public List<ReferalInviteeResponse> listInviteesForCurrentUser(String programId, String referralCode) {
        if (programId == null || programId.isBlank() || referralCode == null || referralCode.isBlank()) {
            throw new IllegalArgumentException("PROGRAM_AND_REFERRAL_CODE_REQUIRED");
        }
        String pid = programId.trim();
        String code = referralCode.trim();
        var currentUser = authHelper.getAuthenticatedUser();

        var codeRow = referalProgramCodeRepository.findByCode(code)
                .orElseThrow(() -> new NotFoundException(
                        NOT_FOUND.formatCode(REFERRAL_CODE_ENTITY),
                        NOT_FOUND.formatMessage("Referral code", code)));

        if (!codeRow.getReferrer().getId().equals(currentUser.getId())) {
            throw new ForbiddenException(
                    FORBIDDEN.getCode(),
                    "Referral code does not belong to the current user");
        }
        if (!codeRow.getReferalProgram().getId().equals(pid)) {
            throw new IllegalArgumentException("REFERRAL_PROGRAM_MISMATCH");
        }
        if (!referalProgramService.isReferalProgramAcceptingReferrals(codeRow.getReferalProgram())) {
            throw new NotFoundException(
                    NOT_FOUND.formatCode(REFERAL_PROGRAM),
                    NOT_FOUND.formatMessage(REFERAL_PROGRAM, pid));
        }

        return userReferalProgramRepository.findInviteesByReferrerProgramAndCode(currentUser, pid, code).stream()
                .map(row -> {
                    var invited = row.getInvitedUser();
                    return ReferalInviteeResponse.builder()
                            .invitedUserId(invited.getId())
                            .email(invited.getEmail())
                            .firstName(invited.getFirstName())
                            .lastName(invited.getLastName())
                            .registeredAt(invited.getCreatedAt())
                            .referralStatus(row.getStatus())
                            .build();
                })
                .toList();
    }

    /**
     * Signup əvvəli: kod {@code referal_program_codes} cədvəlində qeydiyyatdan keçibsə heç nə etmir,
     * əks halda {@link NotFoundException}.
     */
    public void validateReferralCodeForSignup(String ref) {
        if (ref == null || ref.isBlank()) {
            throw new IllegalArgumentException("REFERRAL_CODE_REQUIRED");
        }
        String code = ref.trim();
        var row = referalProgramCodeRepository.findByCode(code);
        if (row.isEmpty()) {
            throw new NotFoundException(
                    NOT_FOUND.formatCode(REFERRAL_CODE_ENTITY),
                    NOT_FOUND.formatMessage("Referral code", code));
        }
        if (!referalProgramService.isReferalProgramAcceptingReferrals(row.get().getReferalProgram())) {
            throw new NotFoundException(
                    NOT_FOUND.formatCode(REFERRAL_CODE_ENTITY),
                    NOT_FOUND.formatMessage("Referral code", code));
        }
    }

    /**
     * {@code ref} — referal kodu (hər kod tək bir proqrama bağlıdır).
     * {@code programCode} — opsional; köhnə klientlər üçün; yeni kodlar {@code referal_program_codes} üzərindən həll olunur.
     */
    public void handleReferral(UserEntity newUser, String ref, String programCode) {
        if (ref == null || ref.isBlank()) {
            return;
        }
        String code = ref.trim();

        ReferalProgramEntity program;
        UserEntity referrer;

        var registered = referalProgramCodeRepository.findByCode(code);
        if (registered.isPresent()) {
            var row = registered.get();
            if (programCode != null && !programCode.isBlank()
                    && !programCode.equals(row.getReferalProgram().getId())) {
                throw new IllegalArgumentException("REFERRAL_PROGRAM_MISMATCH");
            }
            program = row.getReferalProgram();
            if (!referalProgramService.isReferalProgramAcceptingReferrals(program)) {
                return;
            }
            referrer = row.getReferrer();
        } else if (programCode != null && !programCode.isBlank()) {
            program = referalProgramService.findRfProgramIfExists(programCode);
            referrer = userRepository.findByReferralCode(code).orElse(null);
        } else {
            return;
        }

        if (referrer == null) {
            return;
        }

        var opUserRP = userReferalProgramRepository.findByReferalProgramAndReferralCodeAndInvitedUser(
                program, code, newUser);
        if (opUserRP.isEmpty()) {
            userReferalProgramRepository.save(UserReferalProgramEntity.builder()
                    .referrer(referrer)
                    .invitedUser(newUser)
                    .referalProgram(program)
                    .referralCode(code)
                    .status(PENDING)
                    .build());
        }
    }

    public void completeReferral(UserEntity invitedUser) {

        var op = userReferalProgramRepository.findByInvitedUser(invitedUser);

        if (op.isEmpty()) return;

        var referral = op.get();

        referral.setStatus(ACTIVE);

        userReferalProgramRepository.save(referral);
    }
}
