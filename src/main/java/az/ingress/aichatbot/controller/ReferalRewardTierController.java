package az.ingress.aichatbot.controller;

import az.ingress.aichatbot.model.referal.ReferalRewardProgressResponse;
import az.ingress.aichatbot.model.referal.ReferalRewardTierRequest;
import az.ingress.aichatbot.model.referal.ReferalRewardTierResponse;
import az.ingress.aichatbot.model.referal.ReferalRewardTierUpdateRequest;
import az.ingress.aichatbot.service.referal.ReferalRewardTierService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/referal/reward-tiers")
@RequiredArgsConstructor
public class ReferalRewardTierController {

    private final ReferalRewardTierService referalRewardTierService;

    /** Admin/Director: konfiqurasiya siyahısı (user xalı və unlocked olmadan). */
    @GetMapping("/manage")
    public List<ReferalRewardTierResponse> listForManage() {
        return referalRewardTierService.listAllForAdmin();
    }

    @GetMapping
    public ReferalRewardProgressResponse getProgress() {
        return referalRewardTierService.getProgressForCurrentUser();
    }

    @PostMapping
    public ReferalRewardTierResponse create(@RequestBody @Valid ReferalRewardTierRequest request) {
        return referalRewardTierService.create(request);
    }

    @PatchMapping("/{id}")
    public ReferalRewardTierResponse update(
            @PathVariable long id,
            @RequestBody @Valid ReferalRewardTierUpdateRequest request) {
        return referalRewardTierService.update(id, request);
    }


    @PostMapping(value = "/{id}/cover", consumes = "multipart/form-data")
    public ReferalRewardTierResponse uploadRewardTierCoverImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return referalRewardTierService.uploadRewardTierCoverImage(id, file);
    }

    @PostMapping(value = "/{id}/icon", consumes = "multipart/form-data")
    public ReferalRewardTierResponse uploadRewardTierIconImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return referalRewardTierService.uploadRewardTierIconImage(id, file);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        referalRewardTierService.delete(id);
    }
}
