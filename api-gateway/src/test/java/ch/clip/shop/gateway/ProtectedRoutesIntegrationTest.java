package ch.clip.shop.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Integrationstest der geschuetzten Endpunkte am Gateway.
 *
 * <p>Die vier Services werden durch einen WireMock-Server ersetzt, der auf alles
 * mit 200 antwortet. Dadurch zeigt der Statuscode eindeutig, ob die
 * Sicherheitsschicht die Anfrage durchgelassen hat: 200 heisst durchgelassen
 * und weitergeleitet, 401 heisst nicht angemeldet, 403 heisst angemeldet, aber
 * nicht berechtigt.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ProtectedRoutesIntegrationTest {

    static final WireMockServer SERVICES = new WireMockServer(options().dynamicPort());

    static {
        SERVICES.start();
    }

    @DynamicPropertySource
    static void alleServicesAufWireMockZeigen(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + SERVICES.port();
        for (String service : List.of("product-service", "cart-service",
                "order-service", "inventory-service")) {
            registry.add("spring.cloud.discovery.client.simple.instances." + service + "[0].uri",
                    () -> url);
        }
    }

    @AfterAll
    static void wireMockStoppen() {
        SERVICES.stop();
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void vorbereiten() {
        SERVICES.resetAll();
        SERVICES.stubFor(any(anyUrl()).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"ok\":true}")));
    }

    // --- Oeffentlicher Katalog ---

    @Test
    @DisplayName("Den Katalog darf man ohne Anmeldung lesen")
    void katalogIstOeffentlich() {
        assertThat(ruf(HttpMethod.GET, "/products", null).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Den Katalog aendern darf man ohne Token nicht")
    void katalogAendernBrauchtToken() {
        assertThat(ruf(HttpMethod.POST, "/products", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Eine Kundin darf den Katalog nicht aendern")
    void kundinDarfKatalogNichtAendern() {
        assertThat(ruf(HttpMethod.POST, "/products", token("anna", "anna123")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Die Rolle ADMIN darf den Katalog aendern")
    void adminDarfKatalogAendern() {
        assertThat(ruf(HttpMethod.POST, "/products", token("admin", "admin123")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    // --- Warenkorb: nur der eigene ---

    @Test
    @DisplayName("Ohne Token ist der Warenkorb nicht erreichbar")
    void warenkorbBrauchtToken() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Mit erfundenem Token ist der Warenkorb nicht erreichbar")
    void warenkorbMitUngueltigemTokenAbgewiesen() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", "das.ist.keintoken").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Anna darf ihren eigenen Warenkorb oeffnen")
    void eigenerWarenkorbIstErlaubt() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", token("anna", "anna123")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Anna darf den Warenkorb von Bruno nicht oeffnen")
    void fremderWarenkorbIstVerboten() {
        assertThat(ruf(HttpMethod.GET, "/carts/bruno", token("anna", "anna123")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Die Rolle ADMIN darf jeden Warenkorb oeffnen")
    void adminDarfJedenWarenkorbOeffnen() {
        assertThat(ruf(HttpMethod.GET, "/carts/bruno", token("admin", "admin123")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    // --- Weitergabe der Identitaet an die Services ---

    @Test
    @DisplayName("Das Gateway gibt die Benutzer-Id und die Rollen an den Service weiter")
    void gibtBenutzerAnDenServiceWeiter() {
        ruf(HttpMethod.GET, "/carts/anna", token("anna", "anna123"));

        LoggedRequest weitergeleitet = letzteAnfrageAn("/carts/anna");
        assertThat(weitergeleitet.getHeader("X-User-Id")).isEqualTo("anna");
        assertThat(weitergeleitet.getHeader("X-User-Roles")).contains("CUSTOMER");
    }

    @Test
    @DisplayName("Eine selbst mitgeschickte X-User-Id wird verworfen")
    void verwirftGefaelschteBenutzerId() {
        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.set("X-User-Id", "admin");
        kopfzeilen.set("X-User-Roles", "ADMIN");

        ResponseEntity<String> antwort = restTemplate.exchange("/products", HttpMethod.GET,
                new HttpEntity<>(kopfzeilen), String.class);

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);

        LoggedRequest weitergeleitet = letzteAnfrageAn("/products");
        assertThat(weitergeleitet.getHeader("X-User-Id")).isNull();
        assertThat(weitergeleitet.getHeader("X-User-Roles")).isNull();
    }

    // --- Routen von Wellington ---

    @Test
    @DisplayName("Bestellungen brauchen ein Token")
    void bestellungenBrauchenToken() {
        assertThat(ruf(HttpMethod.GET, "/orders", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ruf(HttpMethod.GET, "/orders", token("anna", "anna123")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Den Lagerbestand aendern darf nur die Rolle ADMIN")
    void lagerAendernNurAlsAdmin() {
        assertThat(ruf(HttpMethod.PUT, "/inventory/1", token("anna", "anna123")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ruf(HttpMethod.PUT, "/inventory/1", token("admin", "admin123")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    // --- Hilfsmethoden ---

    private ResponseEntity<String> ruf(HttpMethod methode, String pfad, String token) {
        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            kopfzeilen.setBearerAuth(token);
        }
        return restTemplate.exchange(pfad, methode, new HttpEntity<>("{}", kopfzeilen), String.class);
    }

    private String token(String benutzer, String passwort) {
        try {
            String antwort = restTemplate.postForObject("/auth/login",
                    new LoginRequest(benutzer, passwort), String.class);
            return objectMapper.readTree(antwort).get("token").asText();
        } catch (Exception fehler) {
            throw new IllegalStateException("Anmeldung im Test fehlgeschlagen", fehler);
        }
    }

    private LoggedRequest letzteAnfrageAn(String pfad) {
        List<LoggedRequest> anfragen =
                SERVICES.findAll(getRequestedFor(urlPathEqualTo(pfad)));
        assertThat(anfragen).as("Anfrage an %s wurde weitergeleitet", pfad).isNotEmpty();
        return anfragen.get(anfragen.size() - 1);
    }
}
