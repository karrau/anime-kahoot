package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.service.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LoginController.class)
class LoginControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private AuthenticationManager authenticationManager;
    @MockitoBean private JwtTokenService jwtTokenService;

    @Test
    void login_returnsTokenForValidCredentials() throws Exception {
        // Arrange
        Authentication authenticatedUser = UsernamePasswordAuthenticationToken.authenticated(
                "sakura", null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(authenticationManager.authenticate(any())).thenReturn(authenticatedUser);
        when(jwtTokenService.createToken("sakura", List.of("ROLE_USER"))).thenReturn("test-token");

        // Act and assert
        mockMvc.perform(post("/api/login")
                        .contentType("application/json")
                        .content("{\"username\":\"sakura\",\"password\":\"pass1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("test-token"));

        // Assert
        verify(authenticationManager).authenticate(any());
        verify(jwtTokenService).createToken(eq("sakura"), eq(List.of("ROLE_USER")));
    }

    @Test
    void login_returnsUnauthorizedForInvalidCredentials() throws Exception {
        // Arrange
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        // Act and assert
        mockMvc.perform(post("/api/login")
                        .contentType("application/json")
                        .content("{\"username\":\"sakura\",\"password\":\"wrongpass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid username or password"));

        // Assert
        verify(authenticationManager).authenticate(any());
        verify(jwtTokenService, org.mockito.Mockito.never()).createToken(any(), any());
    }
}
