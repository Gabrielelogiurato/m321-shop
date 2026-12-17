package ch.clip.shop.order;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
@Tag(name = "Bestellungen", description = "Bestellungen des Shops")
public class OrderController {

    /**
     * Wer bestellt, steht in dieser Kopfzeile und nie im Körper der Anfrage.
     *
     * <p>In Woche 14 schickt der Client sie noch selbst mit. Ab Woche 15 setzt
     * das Gateway sie nach der Prüfung des Tokens und verwirft, was ein
     * Client selbst mitgeschickt hat. Der Vertrag bleibt derselbe, es ändert
     * sich nur, wer ihn garantiert.</p>
     */
    private static final String BENUTZER_KOPFZEILE = "X-User-Id";

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Bestellung aus dem eigenen Warenkorb anlegen")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Bestellung angelegt"),
            @ApiResponse(responseCode = "400", description = "Warenkorb ist leer"),
            @ApiResponse(responseCode = "503", description = "Warenkorb nicht erreichbar (Fallback)")
    })
    public ResponseEntity<OrderResponse> anlegen(
            @RequestHeader(BENUTZER_KOPFZEILE) String userId) {
        OrderResponse bestellung = service.create(userId);
        return ResponseEntity.created(URI.create("/orders/" + bestellung.id())).body(bestellung);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Eine Bestellung lesen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bestellung gefunden"),
            @ApiResponse(responseCode = "403", description = "Bestellung gehört einer anderen Person"),
            @ApiResponse(responseCode = "404", description = "Bestellung nicht vorhanden")
    })
    public OrderResponse eine(@PathVariable Long id,
                              @RequestHeader(BENUTZER_KOPFZEILE) String userId) {
        return service.findById(id, userId);
    }

    @GetMapping
    @Operation(summary = "Eigene Bestellungen auflisten, neuste zuerst")
    public List<OrderResponse> eigene(@RequestHeader(BENUTZER_KOPFZEILE) String userId) {
        return service.findByUserId(userId);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Status einer Bestellung ändern")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status geändert"),
            @ApiResponse(responseCode = "400", description = "Statuswechsel nicht erlaubt"),
            @ApiResponse(responseCode = "404", description = "Bestellung nicht vorhanden")
    })
    public OrderResponse statusAendern(@PathVariable Long id,
                                       @RequestBody StatusRequest anfrage) {
        return service.updateStatus(id, anfrage.status());
    }
}
