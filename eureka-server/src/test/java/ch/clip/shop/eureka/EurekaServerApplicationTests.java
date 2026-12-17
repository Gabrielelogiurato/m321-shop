package ch.clip.shop.eureka;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Prueft, dass der Eureka-Server wirklich startet und seine Registry
 * ausliefert.
 *
 * <p>Ein reiner Kontext-Test ("laedt Spring?") waere hier zu schwach: Er
 * wuerde auch dann gruen bleiben, wenn die Annotation
 * {@code @EnableEurekaServer} fehlt. Darum fragen wir die Registry ueber
 * HTTP ab.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Die Registry antwortet und ist zu Beginn leer")
    void liefertDieRegistryAus() {
        HttpHeaders kopfzeilen = new HttpHeaders();
        kopfzeilen.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<String> antwort = restTemplate.exchange(
                "http://localhost:" + port + "/eureka/apps",
                org.springframework.http.HttpMethod.GET,
                new org.springframework.http.HttpEntity<>(kopfzeilen),
                String.class);

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        // Eureka antwortet mit JSON. Die Liste der Anwendungen ist leer,
        // weil im Test kein Service angemeldet ist.
        assertThat(antwort.getBody()).contains("applications");
        assertThat(antwort.getBody()).contains("\"application\":[]");
    }
}
