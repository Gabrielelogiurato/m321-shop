package ch.clip.shop.cart;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/carts")
@Tag(name = "Warenkorb", description = "Warenkorb pro Benutzerin oder Benutzer")
public class CartController {

    private final CartService service;

    public CartController(CartService service) {
        this.service = service;
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Warenkorb lesen",
            description = "Ein unbekannter Benutzer bekommt einen leeren Warenkorb mit der Summe 0.00.")
    public CartResponse getCart(@PathVariable String userId) {
        return service.getCart(userId);
    }

    @PostMapping("/{userId}/items")
    @Operation(summary = "Produkt in den Warenkorb legen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Position hinzugefuegt"),
            @ApiResponse(responseCode = "400", description = "Menge kleiner oder gleich 0"),
            @ApiResponse(responseCode = "404", description = "Produkt im Katalog nicht vorhanden"),
            @ApiResponse(responseCode = "503", description = "Produktkatalog nicht erreichbar (Fallback)")
    })
    public CartResponse addItem(@PathVariable String userId, @RequestBody AddItemRequest request) {
        return service.addItem(userId, request);
    }

    @DeleteMapping("/{userId}/items/{productId}")
    @Operation(summary = "Position aus dem Warenkorb entfernen")
    public CartResponse removeItem(@PathVariable String userId, @PathVariable Long productId) {
        return service.removeItem(userId, productId);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Warenkorb leeren",
            description = "Wird nach einer abgeschlossenen Bestellung vom order-service aufgerufen.")
    public CartResponse clear(@PathVariable String userId) {
        return service.clear(userId);
    }
}
