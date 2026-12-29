package ch.clip.shop.gateway;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Anmeldung und die Auskunft über die eigene Identität, über echtes HTTP.
 *
 * <p>Hier stehen die vier Fälle, die der Auftrag verlangt: gültiges,
 * ungültiges, fehlendes und abgelaufenes Token.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JwtProperties jwtEinstellungen;

    private String anmeldung(String benutzer, String passwort) throws Exception {
        return json.writeValueAsString(new LoginRequest(benutzer, passwort));
    }

    private String tokenVon(String benutzer, String passwort) throws Exception {
        String antwort = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung(benutzer, passwort)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(antwort).get("token").asText();
    }

    @Test
    @DisplayName("Richtiges Passwort liefert ein Token mit Benutzername und Rollen")
    void meldetAn() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung("anna", "anna123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("anna"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    @DisplayName("Die Rolle ADMIN kommt in der Antwort mit")
    void meldetAdminAn() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", org.hamcrest.Matchers.hasItems("ADMIN", "CUSTOMER")));
    }

    @Test
    @DisplayName("Falsches Passwort liefert 401")
    void lehntFalschesPasswortAb() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung("anna", "falsch")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Unbekannter Benutzer bekommt dieselbe Meldung wie bei falschem Passwort")
    void verraetKeineBenutzernamen() throws Exception {
        String beiFalschemPasswort = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung("anna", "falsch")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        String beiUnbekanntemBenutzer = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung("gibtesnicht", "egal")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        // Beide Meldungen müssen gleich lauten. Wäre eine davon
        // «Benutzer unbekannt», liessen sich gültige Benutzernamen erraten.
        org.assertj.core.api.Assertions
                .assertThat(json.readTree(beiUnbekanntemBenutzer).get("message").asText())
                .isEqualTo(json.readTree(beiFalschemPasswort).get("message").asText());
    }

    @Test
    @DisplayName("Leeres Passwort liefert 400")
    void lehntLeeresPasswortAb() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(anmeldung("anna", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Mit gültigem Token liefert /auth/me den eigenen Namen")
    void liefertEigeneIdentitaet() throws Exception {
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + tokenVon("anna", "anna123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("anna"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));
    }

    @Test
    @DisplayName("Ohne Token liefert /auth/me 401")
    void lehntFehlendesTokenAb() throws Exception {
        mockMvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Ein erfundenes Token liefert 401")
    void lehntUngueltigesTokenAb() throws Exception {
        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer das.ist.keintoken"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Ein abgelaufenes Token liefert 401")
    void lehntAbgelaufenesTokenAb() throws Exception {
        // Mit demselben Schlüssel gebaut, aber vor zwei Stunden ausgestellt
        // und nur eine Stunde gültig.
        JwtService vonGestern = new JwtService(jwtEinstellungen,
                Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC));
        String abgelaufen = vonGestern.stelleAus("anna", List.of("CUSTOMER"));

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + abgelaufen))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Ein Token ohne das Wort Bearer wird nicht akzeptiert")
    void lehntTokenOhneBearerAb() throws Exception {
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", tokenVon("anna", "anna123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Ein Token mit fremder Signatur liefert 401")
    void lehntFremdeSignaturAb() throws Exception {
        JwtService fremder = new JwtService(
                new JwtProperties("ein-voellig-anderer-schluessel-mit-mindestens-32-zeichen",
                        Duration.ofHours(1), jwtEinstellungen.issuer()),
                Clock.systemUTC());

        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer "
                                + fremder.stelleAus("anna", List.of("ADMIN"))))
                .andExpect(status().isUnauthorized());
    }
}
