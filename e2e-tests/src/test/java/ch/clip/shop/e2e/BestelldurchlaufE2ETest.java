package ch.clip.shop.e2e;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;

import io.restassured.http.ContentType;
import java.time.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Der Bestelldurchlauf an der <b>laufenden</b> Anwendung.
 *
 * <p>Voraussetzung: {@code docker compose up -d}. Echte Services, echte
 * Datenbanken, echtes Kafka. Der Test spricht ausschliesslich das Gateway
 * an (Standard: Port 8080), nie einen Service direkt — genau so ruft auch das
 * Frontend die Anwendung auf.</p>
 *
 * <p>Das ist derselbe Testfall, den wir in Woche 13 aufgeschrieben haben,
 * jetzt als ausführbarer Test.</p>
 */
class BestelldurchlaufE2ETest {

    // Standard ist der Port aus docker-compose.yml. Wer das Gateway lokal auf
    // einen anderen Port legt, gibt die Adresse mit -De2e.gateway=... an.
    private static final String GATEWAY =
            System.getProperty("e2e.gateway", "http://localhost:8080");

    private static final long KABEL = 1L;
    private static final long ADAPTER = 2L;

    @BeforeAll
    static void warteBisDieAnwendungBereitIst() {
        // Nach docker compose up dauert es rund eine Minute, bis sich alle
        // Services bei Eureka gemeldet haben UND das Gateway seinen
        // Lastverteiler aufgefrischt hat. Vorher antwortet es mit 500
        // "Unable to find instance for ...".
        //
        // Geprueft wird jeder Service, den dieser Test anspricht — nicht nur
        // einer. Beim ersten Versuch stand hier nur /products, und der Test
        // scheiterte reihenweise am cart-service, der noch nicht bereit war.
        // Genau diese Unzuverlaessigkeit soll ein End-to-End-Test nicht
        // haben.
        await().atMost(Duration.ofMinutes(4)).pollInterval(Duration.ofSeconds(5))
                .ignoreExceptions()
                .untilAsserted(() -> given().baseUri(GATEWAY)
                        .when().get("/products")
                        .then().statusCode(200).body("size()", greaterThan(0)));

        String admin = anmelden("admin", "admin123");

        await().atMost(Duration.ofMinutes(3)).pollInterval(Duration.ofSeconds(5))
                .ignoreExceptions()
                .untilAsserted(() -> {
                    als(admin).when().get("/carts/admin").then().statusCode(200);
                    als(admin).when().get("/orders").then().statusCode(200);
                    als(admin).when().get("/inventory/" + KABEL).then().statusCode(200);
                });
    }

    private static String anmelden(String benutzer, String passwort) {
        return given().baseUri(GATEWAY).contentType(ContentType.JSON)
                .body("""
                      {"username":"%s","password":"%s"}
                      """.formatted(benutzer, passwort))
                .when().post("/auth/login")
                .then().statusCode(200)
                .extract().path("token");
    }

    private static io.restassured.specification.RequestSpecification als(String token) {
        return given().baseUri(GATEWAY).contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token);
    }

    private static void leereWarenkorb(String token, String benutzer) {
        als(token).when().delete("/carts/" + benutzer).then().statusCode(204);
    }

    private static int verfuegbar(String adminToken, long produkt) {
        return als(adminToken).when().get("/inventory/" + produkt)
                .then().statusCode(200).extract().path("available");
    }

    private static int reserviert(String adminToken, long produkt) {
        return als(adminToken).when().get("/inventory/" + produkt)
                .then().statusCode(200).extract().path("reserved");
    }

    @Test
    @DisplayName("Der ganze Durchlauf: anmelden, Warenkorb, bestellen, Lager reserviert")
    void bestellungReserviertBestandImLager() {
        String anna = anmelden("anna", "anna123");
        String admin = anmelden("admin", "admin123");
        leereWarenkorb(anna, "anna");

        int vorher = verfuegbar(admin, KABEL);

        // 1. Produkt in den Warenkorb. Preis und Name holt der cart-service
        //    selbst beim Katalog.
        als(anna).body("""
                   {"productId":%d,"quantity":2}
                   """.formatted(KABEL))
                .when().post("/carts/anna/items")
                .then().statusCode(200)
                .body("items.size()", equalTo(1))
                .body("items[0].quantity", equalTo(2));

        // 2. Bestellen. Wer bestellt, steht im Token — nicht im Koerper.
        int bestellung = als(anna).when().post("/orders")
                .then().statusCode(201)
                .body("userId", equalTo("anna"))
                .body("status", equalTo("NEU"))
                .body("items.size()", equalTo(1))
                .extract().path("id");

        // 3. Die Bestellung ist danach abrufbar.
        als(anna).when().get("/orders/" + bestellung)
                .then().statusCode(200)
                .body("userId", equalTo("anna"))
                .body("items[0].productId", equalTo((int) KABEL))
                .body("items[0].quantity", equalTo(2));

        // 4. Der Warenkorb ist leer.
        als(anna).when().get("/carts/anna")
                .then().statusCode(200)
                .body("items.size()", equalTo(0));

        // 5. Die Reservierung kommt ueber Kafka und damit verzoegert.
        //    Awaitility statt Thread.sleep: ein festes Warten ist entweder
        //    zu kurz und der Test wird unzuverlaessig, oder zu lang und er
        //    bremst jeden Durchlauf.
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofSeconds(1))
                .ignoreExceptions()
                .untilAsserted(() -> als(anna)
                        .when().get("/inventory/reservations/" + bestellung)
                        .then().statusCode(200)
                        .body("status", equalTo("ERFOLGREICH"))
                        .body("quantity", equalTo(2)));

        // 6. Und der Bestand ist tatsaechlich um genau 2 gesunken.
        als(admin).when().get("/inventory/" + KABEL)
                .then().statusCode(200)
                .body("available", equalTo(vorher - 2))
                .body("reserved", greaterThan(0));
    }

    @Test
    @DisplayName("Ohne Token kommt man weder an den Warenkorb noch an Bestellungen")
    void ohneTokenKeinZugriff() {
        given().baseUri(GATEWAY).when().get("/carts/anna").then().statusCode(401);
        given().baseUri(GATEWAY).when().get("/orders").then().statusCode(401);

        // Der Katalog bleibt offen.
        given().baseUri(GATEWAY).when().get("/products").then().statusCode(200);
    }

    @Test
    @DisplayName("Einen fremden Warenkorb darf man nicht öffnen")
    void fremderWarenkorbIstVerboten() {
        als(anmelden("anna", "anna123")).when().get("/carts/bruno")
                .then().statusCode(403);
    }

    @Test
    @DisplayName("Eine erfundene X-User-Id wird verworfen")
    void gefaelschteIdentitaetWirdVerworfen() {
        String anna = anmelden("anna", "anna123");
        leereWarenkorb(anna, "anna");

        als(anna).body("""
                   {"productId":%d,"quantity":1}
                   """.formatted(ADAPTER))
                .when().post("/carts/anna/items").then().statusCode(200);

        // Anna behauptet beim Bestellen, bruno zu sein.
        als(anna).header("X-User-Id", "bruno").header("X-User-Roles", "ADMIN")
                .when().post("/orders")
                .then().statusCode(201)
                .body("userId", equalTo("anna"));
    }

    @Test
    @DisplayName("Aus einem leeren Warenkorb entsteht keine Bestellung")
    void leererWarenkorbErzeugtKeineBestellung() {
        String anna = anmelden("anna", "anna123");
        leereWarenkorb(anna, "anna");

        als(anna).when().post("/orders").then().statusCode(400);
    }

    @Test
    @DisplayName("Den Lagerbestand ändern darf nur die Rolle ADMIN")
    void bestandAendernNurAlsAdmin() {
        als(anmelden("anna", "anna123")).body("""
                   {"available":99}
                   """)
                .when().put("/inventory/" + KABEL)
                .then().statusCode(403);

        als(anmelden("admin", "admin123")).body("""
                   {"available":99}
                   """)
                .when().put("/inventory/" + KABEL)
                .then().statusCode(200)
                .body("available", equalTo(99));
    }

    @Test
    @DisplayName("Reicht der Bestand nicht, entsteht die Bestellung trotzdem — die Reservierung wird abgelehnt")
    void zuGrosseMengeWirdAbgelehnt() {
        String bruno = anmelden("bruno", "bruno123");
        String admin = anmelden("admin", "admin123");
        leereWarenkorb(bruno, "bruno");

        // Bestand klein setzen, damit die Menge sicher nicht reicht.
        als(admin).body("""
                   {"available":3}
                   """).when().put("/inventory/" + ADAPTER).then().statusCode(200);

        // Reservierungen aus frueheren Laeufen bleiben im Lager stehen —
        // PUT setzt nur den verfuegbaren Bestand. Darum wird hier der
        // Vorzustand gemessen statt eine feste Zahl erwartet.
        int reserviertVorher = reserviert(admin, ADAPTER);

        als(bruno).body("""
                   {"productId":%d,"quantity":10}
                   """.formatted(ADAPTER))
                .when().post("/carts/bruno/items").then().statusCode(200);

        int bestellung = als(bruno).when().post("/orders")
                .then().statusCode(201).extract().path("id");

        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofSeconds(1))
                .ignoreExceptions()
                .untilAsserted(() -> als(bruno)
                        .when().get("/inventory/reservations/" + bestellung)
                        .then().statusCode(200)
                        .body("status", equalTo("ABGELEHNT")));

        // Entscheidend: Es wurde nichts gebucht. Weder ist der verfuegbare
        // Bestand gesunken, noch ist etwas dazureserviert worden.
        als(admin).when().get("/inventory/" + ADAPTER)
                .then().statusCode(200)
                .body("available", equalTo(3))
                .body("reserved", equalTo(reserviertVorher));
    }
}
