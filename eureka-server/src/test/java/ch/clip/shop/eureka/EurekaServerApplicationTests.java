package ch.clip.shop.eureka;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Integrationstest: Der Eureka-Server startet und liefert seine Registry aus.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void registryIstErreichbarUndLiefertDieAnwendungsliste() {
        ResponseEntity<String> antwort =
                restTemplate.getForEntity("http://localhost:" + port + "/eureka/apps", String.class);

        assertThat(antwort.getStatusCode()).isEqualTo(HttpStatus.OK);
        // Der Server antwortet als JSON. Im Test ist noch kein Service
        // registriert, deshalb ist die Liste leer.
        assertThat(antwort.getBody())
                .contains("\"applications\"")
                .contains("\"application\":[]");
    }
}
