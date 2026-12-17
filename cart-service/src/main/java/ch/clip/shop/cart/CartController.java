package ch.clip.shop.cart;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/carts")
@Tag(name = "Warenkorb", description = "Der Warenkorb einer Person")
public class CartController {

    private final CartService service;

    public CartController(CartService service) {
        this.service = service;
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Den Warenkorb einer Person lesen",
            description = "Wer noch nichts hineingelegt hat, bekommt einen leeren Warenkorb.")
    public CartResponse warenkorb(@PathVariable String userId) {
        return service.findByUserId(userId);
    }

    @PostMapping("/{userId}/items")
    @Operation(summary = "Ein Produkt in den Warenkorb legen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produkt hinzugefügt"),
            @ApiResponse(responseCode = "400", description = "Menge kleiner als 1"),
            @ApiResponse(responseCode = "404", description = "Produkt gibt es im Katalog nicht"),
            @ApiResponse(responseCode = "503", description = "Katalog nicht erreichbar (Fallback)")
    })
    public CartResponse hinzufuegen(@PathVariable String userId,
                                    @RequestBody AddItemRequest anfrage) {
        return service.addItem(userId, anfrage);
    }

    @DeleteMapping("/{userId}/items/{productId}")
    @Operation(summary = "Ein Produkt aus dem Warenkorb entfernen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Position entfernt"),
            @ApiResponse(responseCode = "404", description = "Position liegt nicht im Warenkorb")
    })
    public CartResponse entfernen(@PathVariable String userId, @PathVariable Long productId) {
        return service.removeItem(userId, productId);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Den Warenkorb leeren",
            description = "Wird nach einer Bestellung vom order-service aufgerufen.")
    public ResponseEntity<Void> leeren(@PathVariable String userId) {
        service.clear(userId);
        return ResponseEntity.noContent().build();
    }
}
