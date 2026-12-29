package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
        // Arrange
        when(userDetailsManager.userExists("sakura")).thenReturn(false);
        when(passwordEncoder.encode("pass1234")).thenReturn("hashed-password");

        // Act
        registrationService.register(new RegisterRequest("sakura", "pass1234"));

        // Assert
        ArgumentCaptor<UserDetails> captor =
                ArgumentCaptor.forClass(UserDetails.class);

        verify(userDetailsManager).createUser(captor.capture());

        UserDetails user = captor.getValue();
        assertEquals("sakura", user.getUsername());
        assertEquals("hashed-password", user.getPassword());

        boolean hasRoleUser = false;
        for (GrantedAuthority authority : user.getAuthorities()) {
            if (authority.getAuthority().equals("ROLE_USER")) {
                hasRoleUser = true;
                break;
            }
        }
        assertTrue(hasRoleUser);
    }

    @Test
    void register_rejectsExistingUsername() {
        // Arrange
        when(userDetailsManager.userExists("sakura")).thenReturn(true);

        // Act and assert
        assertThatThrownBy(() -> registrationService.register(new RegisterRequest("sakura", "pass1234")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Username already exists");
        verify(userDetailsManager, never()).createUser(any());
    }
}
