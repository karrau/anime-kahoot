package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.service.RegistrationService;
import ee.taltech.icd0011.anime_guesser.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RegisterController.class)
class RegisterControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private RegistrationService registrationService;

    @Test
    void register_acceptsValidRequest() throws Exception {
        // Arrange
        String request = "{\"username\":\"sakura\",\"password\":\"pass1234\"}";

        // Act
        mockMvc.perform(post("/api/v1/register")
                        .contentType("application/json")
                        .content(request))
                // Assert
                .andExpect(status().isCreated());

        // Assert
        verify(registrationService).register(new RegisterRequest("sakura", "pass1234"));
    }

    @Test
    void register_rejectsInvalidRequest() throws Exception {
        // Arrange
        String request = "{\"username\":\"s\",\"password\":\"x\"}";

        // Act
        mockMvc.perform(post("/api/v1/register")
                        .contentType("application/json")
                        .content(request))
                // Assert
                .andExpect(status().isBadRequest());

        // Assert
        verify(registrationService, never()).register(any());
    }
}
