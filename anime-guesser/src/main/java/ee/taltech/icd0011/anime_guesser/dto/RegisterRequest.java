package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "New user account details")
public record RegisterRequest(
        @Schema(description = "Unique username, 2–20 characters", example = "animefan", minLength = 2, maxLength = 20)
        @NotBlank
        @Size(min = 2, max = 20)
        String username,

        @Schema(description = "Account password, 4–20 characters", example = "safePassword", minLength = 4, maxLength = 20)
        @NotBlank
        @Size(min = 4, max = 20)
        String password
){

}
