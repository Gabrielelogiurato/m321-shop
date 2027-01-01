package ch.clip.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ausstellen und Prüfen von Tokens, ohne Spring und ohne HTTP.
 *
 * <p>Damit sich ein abgelaufenes Token prüfen lässt, bekommt der Dienst eine
 * {@link Clock} von aussen. So lässt sich die Zeit im Test vorstellen, statt
 * im Test tatsächlich zu warten.</p>
 */
class JwtServiceTest {

    private static final Instant JETZT = Instant.parse("2026-12-18T10:00:00Z");
    private static final String SCHLUESSEL =
            "ein-ausreichend-langer-testschluessel-fuer-hs256-mindestens-32-zeichen";

    private JwtService dienst(Instant zeitpunkt, Duration gueltigkeit) {
        return new JwtService(
                new JwtProperties(SCHLUESSEL, gueltigkeit, "shop-api-gateway"),
                Clock.fixed(zeitpunkt, ZoneOffset.UTC));
    }

    private JwtService dienst() {
        return dienst(JETZT, Duration.ofHours(1));
    }

    @Test
    @DisplayName("Ein ausgestelltes Token enthält Benutzername und Rollen")
    void stelltTokenAus() {
        JwtService jwt = dienst();

        String token = jwt.stelleAus("anna", List.of("CUSTOMER"));
        Optional<GeprueftesToken> geprueft = jwt.pruefe(token);

        assertThat(geprueft).isPresent();
        assertThat(geprueft.get().benutzername()).isEqualTo("anna");
        assertThat(geprueft.get().rollen()).containsExactly("CUSTOMER");
    }

    @Test
    @DisplayName("Mehrere Rollen bleiben erhalten")
    void behaeltMehrereRollen() {
        JwtService jwt = dienst();

        Optional<GeprueftesToken> geprueft =
                jwt.pruefe(jwt.stelleAus("admin", List.of("CUSTOMER", "ADMIN")));

        assertThat(geprueft).isPresent();
        assertThat(geprueft.get().rollen()).containsExactlyInAnyOrder("CUSTOMER", "ADMIN");
    }

    @Test
    @DisplayName("Ein Token ohne Rollen wird akzeptiert und liefert eine leere Liste")
    void vertraegtTokenOhneRollen() {
        JwtService jwt = dienst();

        Optional<GeprueftesToken> geprueft = jwt.pruefe(jwt.stelleAus("gast", List.of()));

        assertThat(geprueft).isPresent();
        assertThat(geprueft.get().rollen()).isEmpty();
    }

    @Test
    @DisplayName("Ein abgelaufenes Token wird abgelehnt")
    void lehntAbgelaufenesTokenAb() {
        // Ausgestellt um 10:00 mit einer Stunde Gültigkeit.
        String token = dienst(JETZT, Duration.ofHours(1)).stelleAus("anna", List.of("CUSTOMER"));

        // Geprüft wird um 11:30 — also anderthalb Stunden später.
        JwtService spaeter = dienst(JETZT.plus(Duration.ofMinutes(90)), Duration.ofHours(1));

        assertThat(spaeter.pruefe(token)).isEmpty();
    }

    @Test
    @DisplayName("Kurz vor Ablauf gilt das Token noch")
    void akzeptiertTokenKurzVorAblauf() {
        String token = dienst(JETZT, Duration.ofHours(1)).stelleAus("anna", List.of("CUSTOMER"));

        JwtService kurzVorher = dienst(JETZT.plus(Duration.ofMinutes(59)), Duration.ofHours(1));

        assertThat(kurzVorher.pruefe(token)).isPresent();
    }

    @Test
    @DisplayName("Ein Token mit fremder Signatur wird abgelehnt")
    void lehntFremdeSignaturAb() {
        String fremdesToken = new JwtService(
                new JwtProperties("ein-ganz-anderer-schluessel-der-auch-lang-genug-ist-32",
                        Duration.ofHours(1), "shop-api-gateway"),
                Clock.fixed(JETZT, ZoneOffset.UTC))
                .stelleAus("anna", List.of("ADMIN"));

        // Der Inhalt wäre gültig — nur unterschrieben hat jemand anders.
        assertThat(dienst().pruefe(fremdesToken)).isEmpty();
    }

    @Test
    @DisplayName("Ein Token eines fremden Ausstellers wird abgelehnt")
    void lehntFremdenAusstellerAb() {
        String fremdesToken = new JwtService(
                new JwtProperties(SCHLUESSEL, Duration.ofHours(1), "ein-anderer-dienst"),
                Clock.fixed(JETZT, ZoneOffset.UTC))
                .stelleAus("anna", List.of("CUSTOMER"));

        assertThat(dienst().pruefe(fremdesToken)).isEmpty();
    }

    @Test
    @DisplayName("Erfundene oder leere Zeichenketten werden abgelehnt")
    void lehntUnsinnAb() {
        JwtService jwt = dienst();

        assertThat(jwt.pruefe("das.ist.keintoken")).isEmpty();
        assertThat(jwt.pruefe("")).isEmpty();
        assertThat(jwt.pruefe("   ")).isEmpty();
    }

    @Test
    @DisplayName("Ein nachträglich verändertes Token wird abgelehnt")
    void lehntVeraendertesTokenAb() {
        JwtService jwt = dienst();
        String token = jwt.stelleAus("anna", List.of("CUSTOMER"));

        // Ein Zeichen im Inhaltsteil kippen — die Signatur passt dann nicht mehr.
        String[] teile = token.split("\\.");
        char letztes = teile[1].charAt(teile[1].length() - 1);
        teile[1] = teile[1].substring(0, teile[1].length() - 1) + (letztes == 'A' ? 'B' : 'A');

        assertThat(jwt.pruefe(teile[0] + "." + teile[1] + "." + teile[2])).isEmpty();
    }

    @Test
    @DisplayName("Fehlt der Schlüssel in der Konfiguration, entsteht trotzdem ein gültiges Token")
    void erzeugtZufaelligenSchluesselWennKeinerGesetztIst() {
        // Kein eingebauter Standardschluessel: Ohne JWT_SECRET erzeugt der
        // Dienst beim Start einen zufaelligen. Tokens gelten dann nur, solange
        // der Dienst laeuft — das ist gewollt.
        JwtService ohneSchluessel = new JwtService(
                new JwtProperties("", Duration.ofHours(1), "shop-api-gateway"),
                Clock.fixed(JETZT, ZoneOffset.UTC));

        String token = ohneSchluessel.stelleAus("anna", List.of("CUSTOMER"));

        assertThat(ohneSchluessel.pruefe(token)).isPresent();
    }

    @Test
    @DisplayName("Zwei Dienste ohne Schlüssel akzeptieren die Tokens des anderen nicht")
    void zufallsschluesselSindVerschieden() {
        JwtService einer = new JwtService(new JwtProperties(null, Duration.ofHours(1), "shop-api-gateway"),
                Clock.fixed(JETZT, ZoneOffset.UTC));
        JwtService anderer = new JwtService(new JwtProperties(null, Duration.ofHours(1), "shop-api-gateway"),
                Clock.fixed(JETZT, ZoneOffset.UTC));

        assertThat(anderer.pruefe(einer.stelleAus("anna", List.of("CUSTOMER")))).isEmpty();
    }
}
