package az.ingress.aichatbot.util;


import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.repository.UserRepository;
import az.ingress.aichatbot.exceptions.NotFoundException;
import az.ingress.aichatbot.exceptions.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import static az.ingress.aichatbot.dao.entity.EntityStatus.ACTIVE;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;
import static az.ingress.aichatbot.exceptions.ExceptionConstants.UNAUTHORIZED;


@Component
@Slf4j
@RequiredArgsConstructor
public class AuthHelper {

    private final UserRepository userRepository;
    private static final String USER = "User";


    public UserEntity getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("No authenticated user found in the security context."); // error yox, warn
            throw new UnauthorizedException(UNAUTHORIZED.getCode(), "No authenticated user found");
        }

        String authenticatedEmail = authentication.getName();
        if ("anonymousUser".equals(authenticatedEmail)) {
            log.debug("Anonymous user request detected, skipping user lookup.");
            throw new UnauthorizedException(UNAUTHORIZED.getCode(), "Anonymous user not allowed");
        }

        log.debug("Authenticated user email: {}", authenticatedEmail);

        return userRepository.findByEmailAndStatus(authenticatedEmail, ACTIVE)
                .orElseThrow(() -> {
                    log.warn("UserEntity with email {} not found or is inactive", authenticatedEmail); // warn kifayətdir
                    return new NotFoundException(
                            NOT_FOUND.formatCode(USER),
                            NOT_FOUND.formatMessage(USER, authenticatedEmail));
                });
    }
}


