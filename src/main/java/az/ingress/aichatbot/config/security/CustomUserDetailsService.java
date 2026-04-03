package az.ingress.aichatbot.config.security;

import az.ingress.aichatbot.dao.repository.UserRepository;
import az.ingress.aichatbot.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import static az.ingress.aichatbot.exceptions.ExceptionConstants.NOT_FOUND;


@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private static final String USER = "User";

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmail(email).orElseThrow(() -> new NotFoundException(
                NOT_FOUND.formatCode(USER),
                NOT_FOUND.formatMessage(USER, email)));
    }
}
