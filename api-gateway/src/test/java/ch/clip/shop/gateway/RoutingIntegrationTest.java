package ch.clip.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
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
 * Prüft, dass das Gateway die vier Pfade an die richtigen Services weiterleitet.
 *
 * <p>Hinter dem Gateway stehen vier WireMock-Server, einer pro Service. Jeder
 * antwortet mit seinem eigenen Namen. Landet eine Anfrage beim falschen
 * Server, fällt das sofort auf.</p>
 *
 * <p>Eureka ist im Test abgeschaltet. Die Namen aus {@code lb://} löst
 * stattdessen der einfache Discovery-Client aus der Konfiguration auf.</p>
 *
 * <p>Seit Woche 15 sind die meisten Pfade geschützt. Dieser Test meldet sich
 * deshalb an, bevor er sie aufruft — geprüft wird hier weiterhin nur das
 * Routing, nicht die Zugriffsregeln. Die stehen in
 * {@link ProtectedRoutesIntegrationTest}.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RoutingIntegrationTest {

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
        antwortetMitNamen(PRODUCT, "/products", "product-service");
        antwortetMitNamen(CART, "/carts/anna", "cart-service");
        antwortetMitNamen(ORDER, "/orders", "order-service");
        antwortetMitNamen(INVENTORY, "/inventory/1", "inventory-service");
    }

    private void antwortetMitNamen(WireMockServer server, String pfad, String name) {
        server.resetAll();
        server.stubFor(WireMock.get(WireMock.urlEqualTo(pfad))
                .willReturn(WireMock.aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"service\":\"" + name + "\"}")));
    }

    private ResponseEntity<String> ueberDasGateway(String pfad) {
        return ueberDasGateway(pfad, token());
    }

    private ResponseEntity<String> ueberDasGateway(String pfad, String token) {
        HttpHeaders kopfzeilen = new HttpHeaders();
        if (token != null) {
            kopfzeilen.set("Authorization", "Bearer " + token);
        }
        return restTemplate.exchange("http://localhost:" + port + pfad, HttpMethod.GET,
                new HttpEntity<>(kopfzeilen), String.class);
    }

    /** Meldet sich als anna an. Für die geschützten Pfade nötig. */
    private String token() {
        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange("http://localhost:" + port + "/auth/login",
                HttpMethod.POST,
                new HttpEntity<>("{\"username\":\"anna\",\"password\":\"anna123\"}",
                        kopfzeilen),
                LoginResponse.class).getBody().token();
    }

    @Test
    @DisplayName("/products landet beim product-service")
    void leitetProdukteWeiter() {
        // Der Katalog ist offen, hier braucht es kein Token.
        ResponseEntity<String> antwort = ueberDasGateway("/products", null);

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(antwort.getBody()).contains("product-service");
        PRODUCT.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/products")));
    }

    @Test
    @DisplayName("/carts landet beim cart-service")
    void leitetWarenkorbWeiter() {
        ResponseEntity<String> antwort = ueberDasGateway("/carts/anna");

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(antwort.getBody()).contains("cart-service");
        CART.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/carts/anna")));
    }

    @Test
    @DisplayName("/orders landet beim order-service")
    void leitetBestellungenWeiter() {
        assertThat(ueberDasGateway("/orders").getBody()).contains("order-service");
        ORDER.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/orders")));
    }

    @Test
    @DisplayName("/inventory landet beim inventory-service")
    void leitetLagerWeiter() {
        assertThat(ueberDasGateway("/inventory/1").getBody()).contains("inventory-service");
        INVENTORY.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/inventory/1")));
    }

    @Test
    @DisplayName("Der Pfad wird unverändert weitergereicht, nicht abgeschnitten")
    void reichtDenPfadUnveraendertWeiter() {
        PRODUCT.stubFor(WireMock.get(WireMock.urlEqualTo("/products/42"))
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{}")));

        ueberDasGateway("/products/42");

        PRODUCT.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/products/42")));
    }

    @Test
    @DisplayName("Ein unbekannter Pfad liefert angemeldet 404, ohne Anmeldung 401")
    void unbekannterPfad() {
        assertThat(ueberDasGateway("/gibtesnicht").getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        // Ohne Token kommt 401 statt 404. Das ist Absicht: So lässt sich von
        // aussen nicht herausfinden, welche Pfade es überhaupt gibt.
        assertThat(ueberDasGateway("/gibtesnicht", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Der Statuscode des Services kommt unverändert zurück")
    void reichtDenStatuscodeWeiter() {
        PRODUCT.stubFor(WireMock.get(WireMock.urlEqualTo("/products/999"))
                .willReturn(WireMock.aResponse().withStatus(404)));

        assertThat(ueberDasGateway("/products/999", null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Auch POST wird weitergeleitet, nicht nur GET")
    void leitetAuchPostWeiter() {
        CART.stubFor(WireMock.post(WireMock.urlEqualTo("/carts/anna/items"))
                .willReturn(WireMock.aResponse().withStatus(200).withBody("{\"ok\":true}")));

        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.setContentType(MediaType.APPLICATION_JSON);
        kopfzeilen.set("Authorization", "Bearer " + token());
        ResponseEntity<String> antwort = restTemplate.exchange(
                "http://localhost:" + port + "/carts/anna/items",
                HttpMethod.POST,
                new HttpEntity<>("{\"productId\":1,\"quantity\":1}", kopfzeilen),
                String.class);

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        CART.verify(1, WireMock.postRequestedFor(WireMock.urlEqualTo("/carts/anna/items")));
    }
}
