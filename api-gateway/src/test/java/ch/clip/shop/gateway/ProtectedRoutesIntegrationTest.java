package ch.clip.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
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
 * Die Zugriffsregeln des Gateways, über echtes HTTP mit echten Services
 * dahinter (gespielt von WireMock).
 *
 * <p>Geprüft wird vor allem der Unterschied zwischen <b>401</b> und
 * <b>403</b>: 401 heisst «nicht angemeldet», 403 heisst «angemeldet, aber
 * nicht berechtigt». Wer beides gleich behandelt, verrät dem Aufrufer
 * entweder zu viel oder zu wenig.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ProtectedRoutesIntegrationTest {

    static final WireMockServer PRODUCT = neuerServer();
    static final WireMockServer CART = neuerServer();
    static final WireMockServer ORDER = neuerServer();
    static final WireMockServer INVENTORY = neuerServer();

    private static WireMockServer neuerServer() {
        WireMockServer server =
                new WireMockServer(WireMockConfiguration.options().dynamicPort());
        server.start();
        return server;
    }

    @DynamicPropertySource
    static void dienste(DynamicPropertyRegistry registry) {
        eintragen(registry, "product-service", PRODUCT);
        eintragen(registry, "cart-service", CART);
        eintragen(registry, "order-service", ORDER);
        eintragen(registry, "inventory-service", INVENTORY);
    }

    private static void eintragen(DynamicPropertyRegistry registry, String name,
                                  WireMockServer server) {
        registry.add("spring.cloud.discovery.client.simple.instances." + name + "[0].uri",
                () -> "http://localhost:" + server.port());
    }

    @AfterAll
    static void aufraeumen() {
        PRODUCT.stop();
        CART.stop();
        ORDER.stop();
        INVENTORY.stop();
    }

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        for (WireMockServer server : List.of(PRODUCT, CART, ORDER, INVENTORY)) {
            server.resetAll();
            // Alles, was ankommt, wird mit 200 beantwortet. Dieser Test prüft
            // die Türsteher-Rolle des Gateways, nicht die Fachlogik dahinter.
            server.stubFor(WireMock.any(WireMock.anyUrl())
                    .willReturn(WireMock.aResponse().withStatus(200)
                            .withHeader("Content-Type", "application/json")
                            .withBody("{\"ok\":true}")));
        }
    }

    // --- Hilfsmittel ---

    private String tokenVon(String benutzer, String passwort) {
        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<LoginResponse> antwort = restTemplate.exchange(
                url("/auth/login"), HttpMethod.POST,
                new HttpEntity<>("{\"username\":\"%s\",\"password\":\"%s\"}"
                        .formatted(benutzer, passwort), kopfzeilen),
                LoginResponse.class);
        return antwort.getBody().token();
    }

    private String url(String pfad) {
        return "http://localhost:" + port + pfad;
    }

    private ResponseEntity<String> ruf(HttpMethod methode, String pfad, String token) {
        return ruf(methode, pfad, token, new HttpHeaders());
    }

    private ResponseEntity<String> ruf(HttpMethod methode, String pfad, String token,
                                       HttpHeaders zusatz) {
        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.addAll(zusatz);
        kopfzeilen.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            kopfzeilen.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange(url(pfad), methode,
                new HttpEntity<>("{}", kopfzeilen), String.class);
    }

    // --- Katalog ---

    @Test
    @DisplayName("Im Katalog darf man ohne Anmeldung stöbern")
    void katalogIstOeffentlich() {
        assertThat(ruf(HttpMethod.GET, "/products", null).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(ruf(HttpMethod.GET, "/products/1", null).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Den Katalog ändern braucht ein Token: ohne Token 401")
    void katalogAendernBrauchtToken() {
        assertThat(ruf(HttpMethod.POST, "/products", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Eine Kundin darf den Katalog nicht ändern: 403, nicht 401")
    void kundinDarfKatalogNichtAendern() {
        assertThat(ruf(HttpMethod.POST, "/products", tokenVon("anna", "anna123"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Die Rolle ADMIN darf den Katalog ändern")
    void adminDarfKatalogAendern() {
        assertThat(ruf(HttpMethod.POST, "/products", tokenVon("admin", "admin123"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // --- Warenkorb ---

    @Test
    @DisplayName("Ohne Token kein Warenkorb")
    void warenkorbBrauchtToken() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Mit erfundenem Token kein Warenkorb")
    void warenkorbMitUngueltigemTokenAbgewiesen() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", "das.ist.keintoken").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Den eigenen Warenkorb darf man öffnen")
    void eigenerWarenkorbIstErlaubt() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", tokenVon("anna", "anna123"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Einen fremden Warenkorb darf man nicht öffnen: 403")
    void fremderWarenkorbIstVerboten() {
        assertThat(ruf(HttpMethod.GET, "/carts/bruno", tokenVon("anna", "anna123"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Auch Unterpfade eines fremden Warenkorbs sind verboten")
    void fremderWarenkorbAuchInUnterpfaden() {
        assertThat(ruf(HttpMethod.POST, "/carts/bruno/items", tokenVon("anna", "anna123"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Die Rolle ADMIN darf jeden Warenkorb öffnen")
    void adminDarfJedenWarenkorbOeffnen() {
        assertThat(ruf(HttpMethod.GET, "/carts/anna", tokenVon("admin", "admin123"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // --- Bestellungen und Lager ---

    @Test
    @DisplayName("Bestellungen brauchen ein Token")
    void bestellungenBrauchenToken() {
        assertThat(ruf(HttpMethod.GET, "/orders", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ruf(HttpMethod.GET, "/orders", tokenVon("anna", "anna123"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Lagerbestand lesen darf jede angemeldete Person, ändern nur ADMIN")
    void lagerAendernNurAlsAdmin() {
        String anna = tokenVon("anna", "anna123");

        assertThat(ruf(HttpMethod.GET, "/inventory/1", anna).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(ruf(HttpMethod.PUT, "/inventory/1", anna).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ruf(HttpMethod.PUT, "/inventory/1", tokenVon("admin", "admin123"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // --- Weitergabe der Identität ---

    @Test
    @DisplayName("Die geprüfte Identität kommt als X-User-Id beim Service an")
    void gibtBenutzerAnDenServiceWeiter() {
        ruf(HttpMethod.GET, "/orders", tokenVon("anna", "anna123"));

        LoggedRequest beimService = ORDER.findAll(
                WireMock.getRequestedFor(WireMock.urlEqualTo("/orders"))).get(0);

        assertThat(beimService.getHeader("X-User-Id")).isEqualTo("anna");
        assertThat(beimService.getHeader("X-User-Roles")).contains("CUSTOMER");
    }

    @Test
    @DisplayName("Eine selbst gesetzte X-User-Id wird verworfen")
    void verwirftGefaelschteBenutzerId() {
        HttpHeaders gefaelscht = new HttpHeaders();
        gefaelscht.set("X-User-Id", "admin");
        gefaelscht.set("X-User-Roles", "ADMIN");

        ruf(HttpMethod.GET, "/orders", tokenVon("anna", "anna123"), gefaelscht);

        LoggedRequest beimService = ORDER.findAll(
                WireMock.getRequestedFor(WireMock.urlEqualTo("/orders"))).get(0);

        // Entscheidend: Der Service sieht anna, nicht admin. Sonst könnte
        // jede angemeldete Person sich bei den Services als jemand anders
        // ausgeben.
        assertThat(beimService.getHeader("X-User-Id")).isEqualTo("anna");
        assertThat(beimService.getHeader("X-User-Roles")).doesNotContain("ADMIN");
    }

    @Test
    @DisplayName("Auch auf offenen Pfaden kommt keine erfundene X-User-Id durch")
    void ohneAnmeldungKeineBenutzerId() {
        HttpHeaders gefaelscht = new HttpHeaders();
        gefaelscht.set("X-User-Id", "admin");
        gefaelscht.set("X-User-Roles", "ADMIN");

        // Der Katalog ist offen, die Anfrage geht also durch. Die Identität
        // darf trotzdem nicht beim Service ankommen: Sonst müsste man sich
        // darauf verlassen, dass nie ein offener Pfad zu einem Service führt,
        // der die Kopfzeile liest.
        ruf(HttpMethod.GET, "/products", null, gefaelscht);

        LoggedRequest beimService = PRODUCT.findAll(
                WireMock.getRequestedFor(WireMock.urlEqualTo("/products"))).get(0);

        assertThat(beimService.getHeader("X-User-Id")).isNull();
        assertThat(beimService.getHeader("X-User-Roles")).isNull();
    }
}
