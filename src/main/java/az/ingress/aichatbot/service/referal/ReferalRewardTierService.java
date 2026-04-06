package az.ingress.aichatbot.service.referal;

import az.ingress.aichatbot.dao.entity.ReferalProgramEntity;
import az.ingress.aichatbot.dao.entity.ReferalRewardTierEntity;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.repository.ReferalProgramRepository;
import az.ingress.aichatbot.dao.repository.ReferalRewardTierRepository;
import az.ingress.aichatbot.dao.repository.UserReferalProgramRepository;
import az.ingress.aichatbot.exceptions.NotFoundException;
import az.ingress.aichatbot.model.referal.ReferalRewardProgressResponse;
import az.ingress.aichatbot.model.referal.ReferalRewardTierRequest;
import az.ingress.aichatbot.model.referal.ReferalRewardTierResponse;
import az.ingress.aichatbot.model.referal.ReferalRewardTierUpdateRequest;
import az.ingress.aichatbot.service.FileService;
import az.ingress.aichatbot.util.AuthHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static az.ingress.aichatbot.dao.entity.EntityStatus.ACTIVE;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class ReferalRewardTierService {

    private static final String REWARD_TIER = "Referal-reward-tier";

    private final ReferalRewardTierRepository referalRewardTierRepository;
    private final ReferalProgramRepository referalProgramRepository;
    private final UserReferalProgramRepository userReferalProgramRepository;
    private final AuthHelper authHelper;
    private final FileService fileService;

    @Transactional(readOnly = true)
    public List<ReferalRewardTierResponse> listAllForAdmin() {
        return referalRewardTierRepository.findAllByOrderByDisplayOrderAscPointsThresholdAsc().stream()
                .map(t -> toTierResponse(t, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public ReferalRewardProgressResponse getProgressForCurrentUser() {
        UserEntity user = authHelper.getAuthenticatedUser();
        double current = sumReferralPointsAcrossPrograms(user);
        List<ReferalRewardTierResponse> tiers = referalRewardTierRepository
                .findAllByOrderByDisplayOrderAscPointsThresholdAsc()
                .stream()
                .map(t -> toTierResponse(t, current))
                .toList();
        return ReferalRewardProgressResponse.builder()
                .currentPoints(current)
                .tiers(tiers)
                .build();
    }

    /**
     * Bütün referral proqramları üzrə xalların cəmi: hər proqram üçün
     * (ACTIVE dəvət sayı × {@link ReferalProgramEntity#getEachProgress()}).
     */
    public double sumReferralPointsAcrossPrograms(UserEntity user) {
        double sum = 0;
        for (ReferalProgramEntity program : referalProgramRepository.findAll()) {
            int activeInvites = userReferalProgramRepository.countByReferrerAndReferalProgramAndStatus(
                    user, program, ACTIVE);
            sum += activeInvites * program.getEachProgress();
        }
        return sum;
    }

    @Transactional
    public ReferalRewardTierResponse create(ReferalRewardTierRequest request) {
        var entity = ReferalRewardTierEntity.builder()
                .pointsThreshold(request.getPointsThreshold())
                .giftTitle(request.getGiftTitle().trim())
                .giftDescription(request.getGiftDescription() != null ? request.getGiftDescription().trim() : null)
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .build();
        try {
            entity = referalRewardTierRepository.save(entity);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("REWARD_TIER_POINTS_THRESHOLD_DUPLICATE", e);
        }
        return toTierResponse(entity, null);
    }

    @Transactional
    public ReferalRewardTierResponse update(long id, ReferalRewardTierUpdateRequest request) {
        var entity = fetchReferalTiersIfExists(id);
        if (request.getPointsThreshold() != null) {
            entity.setPointsThreshold(request.getPointsThreshold());
        }
        if (request.getGiftTitle() != null) {
            entity.setGiftTitle(request.getGiftTitle().trim());
        }
        if (request.getGiftDescription() != null) {
            entity.setGiftDescription(request.getGiftDescription().trim());
        }
        if (request.getDisplayOrder() != null) {
            entity.setDisplayOrder(request.getDisplayOrder());
        }
        try {
            entity = referalRewardTierRepository.save(entity);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("REWARD_TIER_POINTS_THRESHOLD_DUPLICATE", e);
        }
        return toTierResponse(entity, null);
    }

    @Transactional
    public ReferalRewardTierResponse uploadRewardTierCoverImage(Long id, MultipartFile file) {
        var entity = fetchReferalTiersIfExists(id);
        String imageUrl = fileService.uploadFile(file);

        entity.setCoverImage(imageUrl);

        var saved = referalRewardTierRepository.save(entity);
        return toTierResponse(saved, null);
    }

    @Transactional
    public ReferalRewardTierResponse uploadRewardTierIconImage(Long id, MultipartFile file) {
        var entity = fetchReferalTiersIfExists(id);
        String imageUrl = fileService.uploadFile(file);
        entity.setIconImage(imageUrl);
        var saved = referalRewardTierRepository.save(entity);
        return toTierResponse(saved, null);
    }

    @Transactional
    public void delete(long id) {
        if (!referalRewardTierRepository.existsById(id)) {
            throw new NotFoundException(NOT_FOUND.formatCode(REWARD_TIER),
                    NOT_FOUND.formatMessage(REWARD_TIER, String.valueOf(id)));
        }
        referalRewardTierRepository.deleteById(id);
    }

    public ReferalRewardTierEntity fetchReferalTiersIfExists(Long id) {
        return referalRewardTierRepository.findById(id).orElseThrow(() ->
                new NotFoundException(NOT_FOUND.formatCode(REWARD_TIER),
                        NOT_FOUND.formatMessage(REWARD_TIER, String.valueOf(id))));
    }

    private static ReferalRewardTierResponse toTierResponse(ReferalRewardTierEntity t, Double currentPointsOrNull) {
        ReferalRewardTierResponse.ReferalRewardTierResponseBuilder b = ReferalRewardTierResponse.builder()
                .id(t.getId())
                .pointsThreshold(t.getPointsThreshold())
                .giftTitle(t.getGiftTitle())
                .giftDescription(t.getGiftDescription())
                .displayOrder(t.getDisplayOrder())
                .coverImage(t.getCoverImage())
                .iconImage(t.getIconImage());
        if (currentPointsOrNull != null) {
            b.unlocked(currentPointsOrNull >= t.getPointsThreshold());
        }
        return b.build();
    }
}
