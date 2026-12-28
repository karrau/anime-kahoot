package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.dto.RegisterRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
public class RegistrationService {
    private final UserDetailsManager userDetailsManager;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserDetailsManager userDetailsManager, PasswordEncoder passwordEncoder) {
        this.userDetailsManager = userDetailsManager;
        this.passwordEncoder = passwordEncoder;
    }

    /** Creates a player account after checking username uniqueness and encoding its password. */
    public void register(RegisterRequest req) {
        if (userDetailsManager.userExists(req.username())) {
            log.warn("Registration failed: username already exists username={}", req.username());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }

        UserDetails user = User
                .withUsername(req.username())
                .password(passwordEncoder.encode(req.password()))
                .roles("USER") // becomes ROLE_USER
                .build();

        userDetailsManager.createUser(user);
        log.info("User registered username={}", req.username());
    }
}
