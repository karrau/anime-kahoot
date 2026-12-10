package ee.taltech.icd0011.anime_guesser.dto;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Standard API error response")
public record ErrorResponse(
        @Schema(description = "HTTP status code", example = "401") int status,
        @Schema(description = "Short description of the error", example = "Unauthorized") String error,
        @Schema(description = "Time when the error occurred") Instant timestamp
) {

    /** Creates an error response and records the current timestamp. */
    public ErrorResponse(int status, String error) {
        this(status, error, Instant.now());
    }
}
