package ch.clip.shop.gateway;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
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
 * Integrationstest der Anmeldung und des geschuetzten Endpunkts /auth/me.
 *
 * <p>Geprueft wird jeder der drei geforderten Faelle: gueltiges Token,
 * ungueltiges Token und gar kein Token.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtProperties jwtProperties;

    // --- Anmeldung ---

    @Test
    @DisplayName("Richtige Zugangsdaten liefern ein Token mit Benutzername und Rolle")
    void meldetBenutzerAn() throws Exception {
        mockMvc.perform(anmeldung("anna", "anna123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.username").value("anna"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"))
                .andExpect(jsonPath("$.expiresInSeconds").value(3600));
    }

    @Test
    @DisplayName("Die Rolle ADMIN steht im Token des Administrators")
    void adminHatDieRolleAdmin() throws Exception {
        mockMvc.perform(anmeldung("admin", "admin123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", org.hamcrest.Matchers.hasItem("ADMIN")));
    }

    @Test
    @DisplayName("Ein falsches Passwort liefert 401 ohne Hinweis auf den Grund")
    void lehntFalschesPasswortAb() throws Exception {
        mockMvc.perform(anmeldung("anna", "falsch"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Benutzername oder Passwort ist falsch."));
    }

    @Test
    @DisplayName("Ein unbekannter Benutzer liefert dieselbe 401-Meldung")
    void lehntUnbekanntenBenutzerAb() throws Exception {
        mockMvc.perform(anmeldung("gibtesnicht", "egal"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Benutzername oder Passwort ist falsch."));
    }

    @Test
    @DisplayName("Ein leeres Passwort liefert 400")
    void lehntLeeresPasswortAb() throws Exception {
        mockMvc.perform(anmeldung("anna", ""))
                .andExpect(status().isBadRequest());
    }

    // --- Geschuetzter Endpunkt /auth/me ---

    @Test
    @DisplayName("Mit gueltigem Token liefert /auth/me den angemeldeten Benutzer")
    void liefertBenutzerMitGueltigemToken() throws Exception {
        String token = holeToken("anna", "anna123");

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("anna"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));
    }

    @Test
    @DisplayName("Ohne Token liefert /auth/me 401")
    void lehntFehlendesTokenAb() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Mit erfundenem Token liefert /auth/me 401")
    void lehntUngueltigesTokenAb() throws Exception {
        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer das.ist.keintoken"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Mit abgelaufenem Token liefert /auth/me 401")
    void lehntAbgelaufenesTokenAb() throws Exception {
        // Dasselbe Geheimnis, aber eine Gueltigkeit, die bereits abgelaufen ist.
        JwtService abgelaufen = new JwtService(
                new JwtProperties(jwtProperties.secret(), Duration.ofSeconds(-60), jwtProperties.issuer()));
        String token = abgelaufen.createToken("anna", List.of("CUSTOMER"));

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Ein Token ohne das Wort Bearer wird nicht akzeptiert")
    void lehntTokenOhneBearerAb() throws Exception {
        String token = holeToken("anna", "anna123");

        mockMvc.perform(get("/auth/me").header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    // --- Hilfsmethoden ---

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder anmeldung(
            String benutzer, String passwort) throws Exception {
        return post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(benutzer, passwort)));
    }

    private String holeToken(String benutzer, String passwort) throws Exception {
        String antwort = mockMvc.perform(anmeldung(benutzer, passwort))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode baum = objectMapper.readTree(antwort);
        return baum.get("token").asText();
    }
}
