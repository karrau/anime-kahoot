package ee.taltech.icd0011.anime_guesser.controller;


import ee.taltech.icd0011.anime_guesser.dto.AuthResponse;
import ee.taltech.icd0011.anime_guesser.dto.LoginRequest;
import ee.taltech.icd0011.anime_guesser.service.JwtTokenService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Authentication", description = "Register accounts and obtain JWT access tokens")
public class LoginController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;

    public LoginController(AuthenticationManager authenticationManager, JwtTokenService jwtTokenService) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
    }


    @PostMapping("/api/login")
    @Operation(summary = "Log in", description = "Authenticates a user and returns a JWT bearer token, valid for one hour.")
    @ApiResponse(responseCode = "200", description = "Login succeeded; response contains the access token")
    @ApiResponse(responseCode = "401", description = "Username or password is incorrect")
    public AuthResponse login(@RequestBody LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );

        List<String> authorities = new ArrayList<>();
        for (GrantedAuthority authority : auth.getAuthorities()) {
            authorities.add(authority.getAuthority());
        }

        String token = jwtTokenService.createToken(auth.getName(), authorities);
        return new AuthResponse(token);
    }
}
