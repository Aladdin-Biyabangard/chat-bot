package az.ingress.aichatbot.service.referal;

import az.ingress.aichatbot.dao.entity.ReferalProgramCodeEntity;
import az.ingress.aichatbot.dao.entity.ReferalProgramEntity;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.repository.ReferalProgramCodeRepository;
import az.ingress.aichatbot.dao.repository.ReferalProgramRepository;
import az.ingress.aichatbot.dao.repository.UserReferalProgramRepository;
import az.ingress.aichatbot.dao.repository.UserRepository;
import az.ingress.aichatbot.exceptions.NotFoundException;
import az.ingress.aichatbot.model.referal.ReferalProgramRequest;
import az.ingress.aichatbot.model.referal.ReferalProgramResponse;
import az.ingress.aichatbot.model.referal.ReferalProgramUpdateRequest;
import az.ingress.aichatbot.util.AuthHelper;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static az.ingress.aichatbot.dao.entity.EntityStatus.ACTIVE;
import static az.ingress.aichatbot.dao.entity.EntityStatus.INACTIVE;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class ReferalProgramService {

    private final ModelMapper modelMapper;
    private final ReferalProgramRepository referalProgramRepository;
    private final AuthHelper authHelper;
    private final UserReferalProgramRepository userReferalProgramRepository;
    private final ReferalProgramCodeRepository referalProgramCodeRepository;

    private final static String REFERAL_PROGRAM = "Referal-program";
    private final UserRepository userRepository;

    public ReferalProgramResponse create(ReferalProgramRequest request) {
        var entity = modelMapper.map(request, ReferalProgramEntity.class);
        entity.setId(request.getProgram());
        entity.setStatus(ACTIVE);
        var savedProgram = referalProgramRepository.save(entity);

        var response = modelMapper.map(savedProgram, ReferalProgramResponse.class);
        var user = authHelper.getAuthenticatedUser();
        var rc = createReferalCodeForUsers();
        user.setReferralCode(rc);
        userRepository.save(user);
        referalProgramCodeRepository.save(ReferalProgramCodeEntity.builder()
                .code(rc)
                .referalProgram(savedProgram)
                .referrer(user)
                .build());
        response.setReferralCode(rc);
        return response;
    }

    public ReferalProgramEntity findRfProgramIfExists(String program) {
        ReferalProgramEntity entity = referalProgramRepository.findById(program).orElseThrow(() ->
                new NotFoundException(NOT_FOUND.formatCode(REFERAL_PROGRAM),
                        NOT_FOUND.formatMessage(REFERAL_PROGRAM, program)));
        if (!isReferalProgramAcceptingReferrals(entity)) {
            throw new NotFoundException(NOT_FOUND.formatCode(REFERAL_PROGRAM),
                    NOT_FOUND.formatMessage(REFERAL_PROGRAM, program));
        }
        return entity;
    }

    /**
     * {@code null} status köhnə sətirlər üçün aktiv hesab olunur.
     */
    public boolean isReferalProgramAcceptingReferrals(ReferalProgramEntity program) {
        return program.getStatus() == null || program.getStatus() == ACTIVE;
    }

    @Transactional
    public ReferalProgramResponse update(String programId, ReferalProgramUpdateRequest request) {
        ReferalProgramEntity entity = referalProgramRepository.findById(programId).orElseThrow(() ->
                new NotFoundException(NOT_FOUND.formatCode(REFERAL_PROGRAM),
                        NOT_FOUND.formatMessage(REFERAL_PROGRAM, programId)));
        if (!isReferalProgramAcceptingReferrals(entity)) {
            throw new NotFoundException(NOT_FOUND.formatCode(REFERAL_PROGRAM),
                    NOT_FOUND.formatMessage(REFERAL_PROGRAM, programId));
        }
        if (request.getHighlight() != null) {
            entity.setHighlight(request.getHighlight());
        }
        if (request.getTitle() != null) {
            entity.setTitle(request.getTitle());
        }
        if (request.getSubtitle() != null) {
            entity.setSubtitle(request.getSubtitle());
        }
        if (request.getEachProgress() != null) {
            entity.setEachProgress(request.getEachProgress());
        }
        if (request.getProgressHint() != null) {
            entity.setProgressHint(request.getProgressHint());
        }
        if (request.getBadges() != null) {
            entity.setBadges(new ArrayList<>(request.getBadges()));
        }
        var saved = referalProgramRepository.save(entity);
        var user = authHelper.getAuthenticatedUser();
        var response = modelMapper.map(saved, ReferalProgramResponse.class);
        response.setProgram(saved.getId());
        response.setReferralCode(resolveProgramReferralCode(saved, user));
        return response;
    }

    @Transactional
    public void deactivate(String programId) {
        ReferalProgramEntity entity = referalProgramRepository.findById(programId).orElseThrow(() ->
                new NotFoundException(NOT_FOUND.formatCode(REFERAL_PROGRAM),
                        NOT_FOUND.formatMessage(REFERAL_PROGRAM, programId)));
        entity.setStatus(INACTIVE);
        referalProgramRepository.save(entity);
    }

    @Transactional
    public List<ReferalProgramResponse> searchReferalProgram() {
        var user = authHelper.getAuthenticatedUser();
        List<ReferalProgramResponse> programs = new ArrayList<>();
        for (ReferalProgramEntity rp : referalProgramRepository.findAll()) {
            if (!isReferalProgramAcceptingReferrals(rp)) {
                continue;
            }
            var response = modelMapper.map(rp, ReferalProgramResponse.class);
            response.setProgram(rp.getId());
            int activeInvites = countActiveInvitesForProgram(user, rp);
            response.setProgressCurrent(activeInvites * rp.getEachProgress());
            response.setReferralCode(resolveProgramReferralCode(rp, user));
            programs.add(response);
        }
        return programs;
    }

    /**
     * Köhnə axında {@code users.referral_code} dolu olanda əvvəl random kod {@code referal_program_codes}-a yazılırdı;
     * boş user sütununa görə yenilənmirdi. İndi mövcud user kodu boşdursa cədvələ həmin kod yazılır,
     * uyğunsuzluq qalıbsa (cədvəldə başqa kod) və user kodu başqa sətirdə istifadə olunmayıbsa cədvəl user ilə uyğunlaşdırılır.
     */
    private String resolveProgramReferralCode(ReferalProgramEntity rp, UserEntity user) {
        var existingOpt = referalProgramCodeRepository.findByReferalProgramAndReferrer(rp, user);
        if (existingOpt.isPresent()) {
            ReferalProgramCodeEntity pc = existingOpt.get();
            String userCode = user.getReferralCode();
            if (userCode != null && !userCode.isBlank()) {
                String ut = userCode.trim();
                if (!ut.equals(pc.getCode()) && referalProgramCodeRepository.findByCode(ut).isEmpty()) {
                    pc.setCode(ut);
                    referalProgramCodeRepository.save(pc);
                }
            }
            return pc.getCode();
        }

        String rfCode = pickNewReferralCodeForProgram(rp, user);
        referalProgramCodeRepository.save(ReferalProgramCodeEntity.builder()
                .code(rfCode)
                .referalProgram(rp)
                .referrer(user)
                .build());
        if (user.getReferralCode() == null || user.getReferralCode().isBlank()) {
            user.setReferralCode(rfCode);
            userRepository.save(user);
        }
        return rfCode;
    }

    private String pickNewReferralCodeForProgram(ReferalProgramEntity rp, UserEntity user) {
        String existing = user.getReferralCode();
        if (existing == null || existing.isBlank()) {
            return createReferalCodeForUsers();
        }
        String t = existing.trim();
        var byCode = referalProgramCodeRepository.findByCode(t);
        if (byCode.isEmpty()) {
            return t;
        }
        var row = byCode.get();
        if (Objects.equals(row.getReferrer().getId(), user.getId())
                && Objects.equals(row.getReferalProgram().getId(), rp.getId())) {
            return t;
        }
        return createReferalCodeForUsers();
    }

    public String createReferalCodeForUsers() {
        return "ING-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    /** Proqram üzrə tamamlanmış (ACTIVE) dəvət olunmuş user sayı. */
    private int countActiveInvitesForProgram(UserEntity user, ReferalProgramEntity program) {
        return userReferalProgramRepository.countByReferrerAndReferalProgramAndStatus(
                user, program, ACTIVE);
    }
}
