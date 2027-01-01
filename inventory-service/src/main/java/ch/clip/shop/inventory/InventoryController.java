package ch.clip.shop.inventory;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inventory")
@Tag(name = "Lager", description = "Bestände und Reservierungen")
public class InventoryController {

    private final ReservationService service;

    public InventoryController(ReservationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Alle Bestände lesen")
    public List<StockResponse> alle() {
        return service.alleBestaende().stream().map(StockResponse::von).toList();
    }

    @GetMapping("/{productId}")
    @Operation(summary = "Bestand eines Produkts lesen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bestand gefunden"),
            @ApiResponse(responseCode = "404", description = "Für dieses Produkt wird kein Bestand geführt")
    })
    public StockResponse bestand(@PathVariable Long productId) {
        return StockResponse.von(service.findeBestand(productId));
    }

    @GetMapping("/reservations/{orderId}")
    @Operation(summary = "Reservierung zu einer Bestellung lesen",
            description = "Zeigt, ob die Kafka-Nachricht im Lager angekommen ist.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservierung gefunden"),
            @ApiResponse(responseCode = "404", description = "Zu dieser Bestellung gibt es keine Reservierung")
    })
    public ReservationResponse reservierung(@PathVariable Long orderId) {
        List<Reservation> reservierungen = service.findeReservierung(orderId);
        if (reservierungen.isEmpty()) {
            throw new ReservationNotFoundException(orderId);
        }
        return ReservationResponse.von(orderId, reservierungen);
    }

    @PutMapping("/{productId}")
    @Operation(summary = "Verfügbaren Bestand setzen",
            description = "Nur für die Rolle ADMIN. Die Rollen kommen in der "
                    + "Kopfzeile X-User-Roles, die das Gateway nach der Prüfung "
                    + "des Tokens setzt.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bestand gesetzt"),
            @ApiResponse(responseCode = "400", description = "Menge negativ"),
            @ApiResponse(responseCode = "403", description = "Rolle ADMIN fehlt")
    })
    public StockResponse setzen(@PathVariable Long productId,
                                @RequestHeader(value = Rollen.KOPFZEILE, required = false)
                                String rollen,
                                @RequestBody StockRequest anfrage) {
        // Zweites Schloss. Das Gateway lässt diesen Aufruf ohnehin nur für
        // ADMIN durch — aber der Bestand ist das Einzige hier, was sich
        // verändern lässt, und ein falsch konfiguriertes Routing soll ihn
        // nicht freigeben.
        Rollen.verlangeAdmin(rollen);

        int menge = anfrage.available() == null ? -1 : anfrage.available();
        return StockResponse.von(service.setzeBestand(productId, menge));
    }
}
