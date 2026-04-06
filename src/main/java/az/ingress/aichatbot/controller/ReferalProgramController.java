package az.ingress.aichatbot.controller;

import az.ingress.aichatbot.model.referal.ReferalInviteeResponse;
import az.ingress.aichatbot.model.referal.ReferalProgramRequest;
import az.ingress.aichatbot.model.referal.ReferalProgramResponse;
import az.ingress.aichatbot.model.referal.ReferalProgramUpdateRequest;
import az.ingress.aichatbot.service.referal.ReferalProgramService;
import az.ingress.aichatbot.service.referal.UserReferalProgramService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/referal")
@RequiredArgsConstructor
public class ReferalProgramController {

    private final ReferalProgramService referalProgramService;
    private final UserReferalProgramService userReferalProgramService;

    @PostMapping
    public ReferalProgramResponse create(@RequestBody @Valid ReferalProgramRequest request) {
        return referalProgramService.create(request);
    }

    @PatchMapping("/{program}")
    public ReferalProgramResponse update(
            @PathVariable String program,
            @RequestBody ReferalProgramUpdateRequest request) {
        return referalProgramService.update(program, request);
    }

    @DeleteMapping("/{program}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable String program) {
        referalProgramService.deactivate(program);
    }

    @GetMapping("/search")
    public List<ReferalProgramResponse> searchReferalProgram() {
        return referalProgramService.searchReferalProgram();
    }

    @GetMapping("/invitees")
    public List<ReferalInviteeResponse> listInvitees(
            @RequestParam String program,
            @RequestParam String ref) {
        return userReferalProgramService.listInviteesForCurrentUser(program, ref);
    }
}
