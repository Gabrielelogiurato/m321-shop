package ch.clip.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Prüft, dass die Messwerte vom öffentlichen Port getrennt sind.
 *
 * <p>Das Gateway ist der einzige Dienst, der von aussen erreichbar ist.
 * Darum laufen seine Actuator-Endpunkte auf einem eigenen Port, der in
 * {@code docker-compose.yml} nicht veröffentlicht wird. Dieser Test hält
 * beides fest: Auf dem öffentlichen Port gibt es sie nicht, auf dem
 * Management-Port schon.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ActuatorIntegrationTest {

    @LocalServerPort
    private int oeffentlicherPort;

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> hole(int port, String pfad) {
        return restTemplate.getForEntity("http://localhost:" + port + pfad, String.class);
    }

    @Test
    @DisplayName("Die beiden Ports sind wirklich verschieden")
    void getrennteports() {
        assertThat(managementPort).isNotEqualTo(oeffentlicherPort);
    }

    @Test
    @DisplayName("Auf dem öffentlichen Port gibt es keine Actuator-Endpunkte")
    void keineMesswerteAufDemOeffentlichenPort() {
        // Kein 200. Ob 401 oder 404 ist zweitrangig — entscheidend ist, dass
        // von aussen nichts zu holen ist.
        assertThat(hole(oeffentlicherPort, "/actuator/prometheus").getStatusCode())
                .isNotEqualTo(HttpStatus.OK);
        assertThat(hole(oeffentlicherPort, "/actuator/health").getStatusCode())
                .isNotEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("Auf dem Management-Port meldet health den Zustand UP")
    void healthAufDemManagementPort() {
        ResponseEntity<String> antwort = hole(managementPort, "/actuator/health");

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(antwort.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    @DisplayName("Auf dem Management-Port liefert prometheus echte Messwerte")
    void prometheusAufDemManagementPort() {
        // Erst eine Anfrage bedienen lassen: http_server_requests entsteht
        // nicht aus dem Nichts, sondern erst durch tatsächlichen Verkehr.
        hole(oeffentlicherPort, "/auth/me");

        ResponseEntity<String> antwort = hole(managementPort, "/actuator/prometheus");

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        // Ein paar Messwerte, die es immer gibt. Ohne diese Prüfung wäre der
        // Test auch mit einer leeren Antwort grün.
        assertThat(antwort.getBody()).contains("jvm_memory_used_bytes");
        assertThat(antwort.getBody()).contains("http_server_requests");
        // Die Kennzeichnung, ohne die sich die Dienste im Diagramm nicht
        // auseinanderhalten liessen.
        assertThat(antwort.getBody()).contains("application=\"api-gateway\"");
    }

    @Test
    @DisplayName("Nicht freigegebene Endpunkte bleiben auch auf dem Management-Port zu")
    void nurFreigegebeneEndpunkte() {
        // env und beans wuerden Konfiguration und Bohnen offenlegen.
        assertThat(hole(managementPort, "/actuator/env").getStatusCode())
                .isNotEqualTo(HttpStatus.OK);
        assertThat(hole(managementPort, "/actuator/beans").getStatusCode())
                .isNotEqualTo(HttpStatus.OK);
    }
}
