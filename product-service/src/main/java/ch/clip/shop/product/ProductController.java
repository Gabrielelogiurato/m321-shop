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
@Tag(name = "Produkte", description = "Der Produktkatalog des Shops")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Alle Produkte auflisten, nach Namen sortiert")
    public List<ProductResponse> alle() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ein einzelnes Produkt lesen")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produkt gefunden"),
            @ApiResponse(responseCode = "404", description = "Produkt nicht vorhanden")
    })
    public ProductResponse eines(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Ein neues Produkt anlegen")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Produkt angelegt"),
            @ApiResponse(responseCode = "400", description = "Name oder Preis unzulaessig")
    })
    public ResponseEntity<ProductResponse> anlegen(@RequestBody ProductRequest anfrage) {
        ProductResponse angelegt = service.create(anfrage);
        return ResponseEntity.created(URI.create("/products/" + angelegt.id())).body(angelegt);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Ein Produkt aendern")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produkt geaendert"),
            @ApiResponse(responseCode = "400", description = "Name oder Preis unzulaessig"),
            @ApiResponse(responseCode = "404", description = "Produkt nicht vorhanden")
    })
    public ProductResponse aendern(@PathVariable Long id, @RequestBody ProductRequest anfrage) {
        return service.update(id, anfrage);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ein Produkt loeschen")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Produkt geloescht"),
            @ApiResponse(responseCode = "404", description = "Produkt nicht vorhanden")
    })
    public ResponseEntity<Void> loeschen(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
