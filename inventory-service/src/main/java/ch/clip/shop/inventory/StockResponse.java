package ch.clip.shop.inventory;

public record StockResponse(Long productId, int available, int reserved, int total) {

    public static StockResponse von(Stock bestand) {
        return new StockResponse(bestand.getProductId(), bestand.getAvailable(),
                bestand.getReserved(), bestand.gesamt());
    }
}
