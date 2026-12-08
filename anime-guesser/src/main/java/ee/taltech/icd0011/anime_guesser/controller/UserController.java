package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.dto.UserResponse;
import ee.taltech.icd0011.anime_guesser.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("api/v1/user")
public class UserController {

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName())
                .map(user -> new UserResponse(user.getId(), user.getUsername()))
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    }
}
