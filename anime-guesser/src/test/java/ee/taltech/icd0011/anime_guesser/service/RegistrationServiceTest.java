package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock private UserDetailsManager userDetailsManager;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private RegistrationService registrationService;

    @Test
    void register_encodesPasswordAndCreatesUser() {
        when(userDetailsManager.userExists("sakura")).thenReturn(false);
        when(passwordEncoder.encode("pass1234")).thenReturn("hashed-password");

        registrationService.register(new RegisterRequest("sakura", "pass1234"));

        verify(userDetailsManager).createUser(argThat(user -> user.getUsername().equals("sakura")
                && user.getPassword().equals("hashed-password")
                && user.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_USER"))));
    }

    @Test
    void register_rejectsExistingUsername() {
        when(userDetailsManager.userExists("sakura")).thenReturn(true);

        assertThatThrownBy(() -> registrationService.register(new RegisterRequest("sakura", "pass1234")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Username already exists");
        verify(userDetailsManager, never()).createUser(org.mockito.ArgumentMatchers.any());
    }
}
