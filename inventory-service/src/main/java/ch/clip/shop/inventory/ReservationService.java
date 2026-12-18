package ch.clip.shop.inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reserviert Lagerbestand für eingegangene Bestellungen.
 *
 * <p>Das Vorgehen in drei Schritten:</p>
 * <ol>
 *   <li><b>Schon verarbeitet?</b> Kafka garantiert nur at-least-once,
 *       dieselbe Nachricht kann also erneut kommen.</li>
 *   <li><b>Mengen zusammenzählen und prüfen</b>, ob <i>alle</i> Positionen
 *       reserviert werden können.</li>
 *   <li><b>Erst wenn alles passt, wird gebucht.</b> Sonst gar nichts, und
 *       die Reservierung wird als ABGELEHNT festgehalten.</li>
 * </ol>
 *
 * <p>Erst prüfen und dann buchen statt mitten im Buchen abzubrechen: So gibt
 * es keine halb reservierte Bestellung und man braucht kein Zurücksetzen.</p>
 */
@Service
@Transactional
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

    private final StockRepository stockRepository;
    private final ReservationRepository reservationRepository;

    public ReservationService(StockRepository stockRepository,
                              ReservationRepository reservationRepository) {
        this.stockRepository = stockRepository;
        this.reservationRepository = reservationRepository;
    }

    public void reserviereFuerBestellung(OrderCreatedEvent ereignis) {
        if (reservationRepository.existsByOrderId(ereignis.orderId())) {
            log.info("Bestellung {} wurde bereits verarbeitet, Nachricht wird übersprungen",
                    ereignis.orderId());
            return;
        }
        if (ereignis.items() == null || ereignis.items().isEmpty()) {
            log.warn("Bestellung {} enthält keine Positionen", ereignis.orderId());
            return;
        }

        Map<Long, Integer> mengeJeProdukt = zaehleMengenZusammen(ereignis.items());

        if (allesVerfuegbar(mengeJeProdukt)) {
            mengeJeProdukt.forEach((produktId, menge) ->
                    stockRepository.findById(produktId).orElseThrow().reserviere(menge));
            speichere(ereignis.orderId(), mengeJeProdukt, ReservationStatus.ERFOLGREICH);
            log.info("Bestellung {}: {} Position(en) reserviert",
                    ereignis.orderId(), mengeJeProdukt.size());
        } else {
            speichere(ereignis.orderId(), mengeJeProdukt, ReservationStatus.ABGELEHNT);
            log.warn("Bestellung {}: Bestand reicht nicht, nichts reserviert",
                    ereignis.orderId());
        }
    }

    @Transactional(readOnly = true)
    public List<Reservation> findeReservierung(Long orderId) {
        return reservationRepository.findByOrderId(orderId);
    }

    @Transactional(readOnly = true)
    public List<Stock> alleBestaende() {
        return stockRepository.findAllByOrderByProductIdAsc();
    }

    @Transactional(readOnly = true)
    public Stock findeBestand(Long productId) {
        return stockRepository.findById(productId)
                .orElseThrow(() -> new ProductNotInStockException(productId));
    }

    /** Setzt den verfügbaren Bestand, oder legt ihn an, falls es ihn noch nicht gibt. */
    public Stock setzeBestand(Long productId, int menge) {
        Optional<Stock> vorhanden = stockRepository.findById(productId);
        if (vorhanden.isPresent()) {
            vorhanden.get().setzeVerfuegbar(menge);
            return stockRepository.save(vorhanden.get());
        }
        if (menge < 0) {
            throw new InvalidQuantityException(menge);
        }
        return stockRepository.save(new Stock(productId, menge));
    }

    /**
     * Dasselbe Produkt kann in einer Bestellung mehrfach vorkommen. Ohne
     * Zusammenzählen würde jede Position einzeln gegen denselben Bestand
     * geprüft: Bei Bestand 5 und zweimal Menge 3 gingen beide Prüfungen
     * durch, obwohl zusammen 6 verlangt werden.
     */
    private Map<Long, Integer> zaehleMengenZusammen(List<OrderCreatedEvent.Position> positionen) {
        Map<Long, Integer> mengen = new LinkedHashMap<>();
        for (OrderCreatedEvent.Position position : positionen) {
            mengen.merge(position.productId(), position.quantity(), Integer::sum);
        }
        return mengen;
    }

    private boolean allesVerfuegbar(Map<Long, Integer> mengeJeProdukt) {
        return mengeJeProdukt.entrySet().stream().allMatch(eintrag ->
                stockRepository.findById(eintrag.getKey())
                        .map(bestand -> bestand.kannReservieren(eintrag.getValue()))
                        .orElse(false));
    }

    private void speichere(Long orderId, Map<Long, Integer> mengeJeProdukt,
                           ReservationStatus status) {
        List<Reservation> reservierungen = new ArrayList<>();
        mengeJeProdukt.forEach((produktId, menge) ->
                reservierungen.add(new Reservation(orderId, produktId, menge, status)));
        reservationRepository.saveAll(reservierungen);
    }
}
