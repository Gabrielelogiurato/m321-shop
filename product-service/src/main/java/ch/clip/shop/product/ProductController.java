package ch.clip.shop.product;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/products")
@Tag(name = "Produkte", description = "Produktkatalog des Shops")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Alle Produkte lesen")
    public List<ProductResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ein Produkt lesen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produkt gefunden"),
            @ApiResponse(responseCode = "404", description = "Produkt nicht vorhanden")
    })
    public ProductResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Ein Produkt anlegen (nur fuer die Rolle ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Produkt angelegt"),
            @ApiResponse(responseCode = "400", description = "Name leer, Preis nicht positiv oder Name vergeben")
    })
    public ResponseEntity<ProductResponse> create(@RequestBody ProductRequest request) {
        ProductResponse angelegt = service.create(request);
        return ResponseEntity.created(URI.create("/products/" + angelegt.id())).body(angelegt);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Ein Produkt aendern (nur fuer die Rolle ADMIN)")
    public ProductResponse update(@PathVariable Long id, @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ein Produkt loeschen (nur fuer die Rolle ADMIN)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
