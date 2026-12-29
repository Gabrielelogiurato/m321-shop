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
 * Anmeldung und Auskunft über die eigene Identität.
 *
 * <p>Nur diese beiden Endpunkte gehören dem Gateway selbst. Alles andere
 * wird weitergeleitet.</p>
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "Anmeldung", description = "Token holen und die eigene Identität prüfen")
public class AuthController {

    /** Spring Security schreibt vor jede Rolle ein ROLE_. Nach aussen stört das. */
    private static final String ROLLENPRAEFIX = "ROLE_";

    private final AuthenticationManager pruefer;
    private final JwtService jwt;

    public AuthController(AuthenticationManager pruefer, JwtService jwt) {
        this.pruefer = pruefer;
        this.jwt = jwt;
    }

    @PostMapping("/login")
    @Operation(summary = "Anmelden und ein Token holen",
            description = "Das Token gehört in jede weitere Anfrage: "
                    + "Authorization: Bearer <token>")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Angemeldet, Token im Körper"),
            @ApiResponse(responseCode = "400", description = "Benutzername oder Passwort fehlt"),
            @ApiResponse(responseCode = "401", description = "Benutzername oder Passwort falsch")
    })
    public LoginResponse login(@Valid @RequestBody LoginRequest anfrage) {
        // Wirft BadCredentialsException, wenn es nicht stimmt. Die Meldung ist
        // bewusst dieselbe für falschen Benutzer und falsches Passwort — sonst
        // liesse sich herausfinden, welche Benutzernamen es gibt.
        Authentication angemeldet = pruefer.authenticate(
                new UsernamePasswordAuthenticationToken(anfrage.username(), anfrage.password()));

        List<String> rollen = rollenVon(angemeldet);
        return new LoginResponse(jwt.stelleAus(angemeldet.getName(), rollen),
                angemeldet.getName(), rollen);
    }

    @GetMapping("/me")
    @Operation(summary = "Wer bin ich?",
            description = "Braucht ein gültiges Token. Nützlich, um im Frontend "
                    + "zu prüfen, ob die Anmeldung noch gilt.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Angemeldet"),
            @ApiResponse(responseCode = "401", description = "Kein oder ungültiges Token")
    })
    public UserInfoResponse me(Authentication angemeldet) {
        return new UserInfoResponse(angemeldet.getName(), rollenVon(angemeldet));
    }

    private List<String> rollenVon(Authentication angemeldet) {
        return angemeldet.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(rolle -> rolle.startsWith(ROLLENPRAEFIX)
                        ? rolle.substring(ROLLENPRAEFIX.length()) : rolle)
                .toList();
    }
}
