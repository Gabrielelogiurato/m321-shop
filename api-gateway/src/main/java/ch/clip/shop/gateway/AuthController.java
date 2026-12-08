package ch.clip.shop.gateway;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Anmeldung am Gateway.
 *
 * <p>Ablauf: Benutzername und Passwort kommen herein, Spring Security prueft
 * sie gegen die hinterlegten BCrypt-Hashes, und bei Erfolg stellt
 * {@link JwtService} ein signiertes Token aus.</p>
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "Anmeldung", description = "Token holen und pruefen")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    @Operation(summary = "Anmelden und ein Token erhalten")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Anmeldung erfolgreich"),
            @ApiResponse(responseCode = "400", description = "Benutzername oder Passwort fehlt"),
            @ApiResponse(responseCode = "401", description = "Benutzername oder Passwort falsch")
    })
    public LoginResponse login(@Valid @RequestBody LoginRequest anfrage) {
        Authentication angemeldet = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(anfrage.username(), anfrage.password()));

        List<String> rollen = leseRollen(angemeldet);
        String token = jwtService.createToken(angemeldet.getName(), rollen);

        return new LoginResponse(token, "Bearer", jwtService.validForSeconds(),
                angemeldet.getName(), rollen);
    }

    @GetMapping("/me")
    @Operation(summary = "Den angemeldeten Benutzer anzeigen",
            description = "Geschuetzt: ohne gueltiges Token gibt es 401.")
    public UserInfoResponse me(Authentication angemeldet) {
        return new UserInfoResponse(angemeldet.getName(), leseRollen(angemeldet));
    }

    /** Spring Security speichert Rollen mit dem Praefix ROLE_, im Token stehen sie ohne. */
    private List<String> leseRollen(Authentication angemeldet) {
        return angemeldet.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(rolle -> rolle.startsWith("ROLE_") ? rolle.substring("ROLE_".length()) : rolle)
                .toList();
    }
}
