package ch.clip.shop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Das Auslesen der Rollen aus der Kopfzeile, ohne Spring und ohne HTTP.
 *
 * <p>Die Fälle wirken kleinlich, sind es aber nicht: Eine Rollenprüfung, die
 * bei einer leeren oder fehlenden Kopfzeile versehentlich durchlässt, ist
 * schlimmer als gar keine.</p>
 */
class RollenTest {

    @Test
    @DisplayName("Eine einzelne Rolle wird gelesen")
    void liestEinzelneRolle() {
        assertThat(Rollen.aus("ADMIN")).containsExactly("ADMIN");
    }

    @Test
    @DisplayName("Mehrere Rollen werden am Komma getrennt")
    void liestMehrereRollen() {
        assertThat(Rollen.aus("CUSTOMER,ADMIN")).containsExactly("CUSTOMER", "ADMIN");
    }

    @Test
    @DisplayName("Leerzeichen um die Rollen stören nicht")
    void ignoriertLeerzeichen() {
        assertThat(Rollen.aus(" CUSTOMER , ADMIN ")).containsExactly("CUSTOMER", "ADMIN");
    }

    @Test
    @DisplayName("Fehlende oder leere Kopfzeile ergibt keine Rollen")
    void vertraegtFehlendeKopfzeile() {
        assertThat(Rollen.aus(null)).isEmpty();
        assertThat(Rollen.aus("")).isEmpty();
        assertThat(Rollen.aus("   ")).isEmpty();
        assertThat(Rollen.aus(",,")).isEmpty();
    }

    @Test
    @DisplayName("ADMIN wird erkannt, auch neben anderen Rollen")
    void erkenntAdmin() {
        assertThat(Rollen.enthaeltAdmin("ADMIN")).isTrue();
        assertThat(Rollen.enthaeltAdmin("CUSTOMER,ADMIN")).isTrue();
        assertThat(Rollen.enthaeltAdmin("ADMIN,CUSTOMER")).isTrue();
    }

    @Test
    @DisplayName("Ohne ADMIN wird nichts durchgelassen")
    void erkenntFehlendesAdmin() {
        assertThat(Rollen.enthaeltAdmin("CUSTOMER")).isFalse();
        assertThat(Rollen.enthaeltAdmin(null)).isFalse();
        assertThat(Rollen.enthaeltAdmin("")).isFalse();
    }

    @Test
    @DisplayName("Eine ähnlich aussehende Rolle gilt nicht als ADMIN")
    void verwechseltKeineAehnlichenRollen() {
        // Wichtig: Wer "ADMINISTRATOR" oder "admin" schickt, ist nicht ADMIN.
        // Eine Pruefung mit contains() auf der ganzen Zeichenkette waere hier
        // durchgefallen.
        assertThat(Rollen.enthaeltAdmin("ADMINISTRATOR")).isFalse();
        assertThat(Rollen.enthaeltAdmin("admin")).isFalse();
        assertThat(Rollen.enthaeltAdmin("NICHT_ADMIN")).isFalse();
    }

    @Test
    @DisplayName("verlangeAdmin lässt ADMIN durch und wirft sonst")
    void verlangtAdmin() {
        assertThatCode(() -> Rollen.verlangeAdmin("CUSTOMER,ADMIN")).doesNotThrowAnyException();

        assertThatThrownBy(() -> Rollen.verlangeAdmin("CUSTOMER"))
                .isInstanceOf(NurFuerAdminException.class);
        assertThatThrownBy(() -> Rollen.verlangeAdmin(null))
                .isInstanceOf(NurFuerAdminException.class);
    }
}
