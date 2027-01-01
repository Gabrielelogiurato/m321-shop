package ch.clip.shop.gateway;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** Benutzername und Passwort für die Anmeldung. */
public record LoginRequest(
        @NotBlank @Schema(example = "anna") String username,
        @NotBlank @Schema(example = "anna123") String password) {
}
