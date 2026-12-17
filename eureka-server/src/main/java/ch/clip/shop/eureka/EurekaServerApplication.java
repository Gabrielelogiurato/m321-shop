package ch.clip.shop.eureka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Die Registratur des Shops.
 *
 * <p>Jeder Service meldet sich beim Start hier an und sagt, unter welcher
 * Adresse er erreichbar ist. Das Gateway fragt diese Liste ab, statt feste
 * Adressen zu kennen. Dadurch kann ein Service umziehen oder mehrfach
 * laufen, ohne dass irgendwo eine Konfiguration angepasst werden muss.</p>
 *
 * <p>Der Server selbst enthaelt keinen eigenen Code. Die ganze Arbeit macht
 * die Annotation {@code @EnableEurekaServer}.</p>
 */
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
