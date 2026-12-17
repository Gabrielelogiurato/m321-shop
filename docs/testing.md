# Teststrategie und Testfälle

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington Dias Santos.

Stand: Woche 14, 17.12.2026.

## Grundsatz

Eine KI schreibt schnell Code, der plausibel aussieht. Ob er stimmt, sieht man
ihm nicht an. Prüfen kann das nur ein Test, der rot wird, wenn das Verhalten
falsch ist. Darum gilt bei uns: **Code ohne Test gilt als ungeprüft.**

Für Fachlogik schreiben wir zuerst den Test, lassen ihn rot laufen und bauen
danach die Umsetzung. Den roten Lauf halten wir fest — ohne ihn wissen wir
nicht, ob der Test überhaupt etwas prüft.

## Testebenen

| Ebene | Was geprüft wird | Werkzeuge | Umfang |
|---|---|---|---|
| Unit | Fachlogik einzeln, ohne Infrastruktur: Warenkorbsumme, Lagerbestand, Statuswechsel einer Bestellung | JUnit 5, AssertJ, Mockito | in jedem Service |
| Integration | Controller, Service, Repository und eine echte Datenbank zusammen | `@SpringBootTest`, MockMvc, Testcontainers | mindestens einer pro Service |
| Fehlerfall | Der Fallback greift, wenn der Partner-Service ausfällt oder zu langsam ist | WireMock | einer pro Circuit Breaker |
| End-to-End | Der ganze Bestelldurchlauf über das Gateway | REST Assured, Awaitility | einer für den Durchlauf unten — *kommt in Woche 16* |

Warum diese Aufteilung: Fachlogik wie die Warenkorbsumme lässt sich ohne
Spring prüfen und läuft in Millisekunden. Alles, wo Serialisierung,
HTTP-Status oder die Datenbank mitspielen, braucht einen echten Kontext, sonst
testet man an der Wirklichkeit vorbei.

Für die Datenbanken nehmen wir Testcontainers statt H2, damit im Test dieselbe
PostgreSQL- und MongoDB-Version läuft wie im Betrieb. H2 verhält sich bei
Datentypen und Fehlermeldungen anders; ein Test gegen H2 kann grün sein und im
Betrieb trotzdem brechen.

## Bestelldurchlauf als Testfall

Das ist der Durchlauf aus [architektur.md](architektur.md), diesmal mit
konkreten Zahlen. Daraus entsteht in Woche 16 der End-to-End-Test.

### Ausgangslage

| Was | Wert |
|---|---|
| Benutzerin | `anna` |
| Produkt 1 | Kabel, 12.90 |
| Produkt 2 | Adapter, 24.00 |
| Lagerbestand Produkt 1 | 10 verfügbar, 0 reserviert |

### Eingaben

1. `POST /auth/login` mit `anna` und ihrem Passwort
2. `POST /carts/anna/items` mit Produkt 1, Menge 2
3. `POST /orders` ohne Körper — wer bestellt, steht im Token

### Erwartetes Ergebnis in jedem beteiligten Service

| Service | Was am Ende stimmen muss |
|---|---|
| `api-gateway` | Die Anmeldung liefert ein Token. Ohne Token wird jeder weitere Aufruf abgewiesen. |
| `product-service` | unverändert — der Katalog wird nur gelesen |
| `cart-service` | Der Warenkorb von `anna` ist **leer**. Vor der Bestellung enthielt er eine Position mit Menge 2 und der Summe **25.80**. |
| `order-service` | Es gibt genau **eine** Bestellung für `anna`, Status `NEU`, Betrag **25.80**, eine Position mit Produkt 1 und Menge 2. |
| `inventory-service` | Für Produkt 1 steht **8 verfügbar und 2 reserviert**. Der Gesamtbestand bleibt 10. Zur Bestellung existiert eine Reservierung mit Status `ERFOLGREICH`. |

### Worauf wir dabei achten müssen

Der letzte Punkt läuft über Kafka und kommt deshalb **verzögert** an. Der Test
muss darauf warten, und zwar mit Awaitility, nicht mit `Thread.sleep`. Ein
festes Warten ist entweder zu kurz und der Test wird unzuverlässig, oder zu
lang und der Test wird unnötig langsam.

Der Test spricht ausschliesslich das Gateway an, nie einen Service direkt.
Genau so ruft auch das Frontend die Anwendung auf.

## Grenz- und Fehlerfälle, die wir prüfen wollen

Neben dem Normalfall gehören diese Fälle dazu. Wir führen sie hier schon
auf, damit sie beim Umsetzen nicht vergessen gehen.

| Fall | Erwartung |
|---|---|
| Leerer Warenkorb, Summe | 0.00, keine Bestellung möglich |
| Menge 0 oder negativ | wird abgelehnt, Warenkorb bleibt unverändert |
| Dasselbe Produkt zweimal hinzufügen | Menge wird erhöht, keine zweite Position |
| Produkt existiert nicht | 404, keine Position im Warenkorb |
| Position entfernen, die gar nicht drin ist | 404 |
| Bestellen mit leerem Warenkorb | 400, kein Kafka-Ereignis |
| `product-service` fällt aus | Fallback greift, der Warenkorb bleibt unverändert |
| Lagerbestand reicht nicht | nichts wird reserviert, Reservierung gilt als abgelehnt |
| Dieselbe Kafka-Nachricht kommt zweimal | wird nur einmal verarbeitet |
| Unerlaubter Statuswechsel, etwa geliefert nach storniert | wird abgelehnt |

## Ergebnis vom 17.12.2026

Befehl: `./mvnw clean verify`. Umgebung: macOS auf Apple Silicon, Java 17
(Temurin 17.0.20), Docker über Colima.

| Modul | Tests | Ergebnis | Dauer |
|---|---|---|---|
| `eureka-server` | 1 | grün | 6,3 s |
| `api-gateway` | 8 | grün | 5,7 s |
| `product-service` | 21 | grün | 6,0 s |
| `cart-service` | 31 | grün | 8,0 s |
| **Total** | **61** | **BUILD SUCCESS** | |

`order-service` und `inventory-service` kommen von Wellington dazu.

### Test zuerst: die roten Läufe

Für die beiden Kernstücke der Fachlogik haben wir zuerst den Test geschrieben
und ihn rot laufen lassen, bevor eine Zeile Umsetzung entstand. Ohne diesen
roten Lauf wüssten wir nicht, ob der Test überhaupt etwas prüft.

| Fachlogik | Roter Lauf | Nach der Umsetzung |
|---|---|---|
| `ProductService` (Preis- und Namensregeln) | 13 Tests: 8 Failures, 5 Errors | 13 grün |
| `Cart` (Mengen und Summen) | 12 Tests: 2 Failures, 10 Errors | 12 grün |

Die Errors stammen daher, dass die Methoden im Gerüst bewusst
`UnsupportedOperationException` geworfen haben. Die Failures sind die Tests,
die schon vorher an einer Assertion gescheitert sind.

### Abgedeckte Grenz- und Fehlerfälle

| Fall | Test |
|---|---|
| Preis 0.00 und negativer Preis | `ProductServiceTest.lehntPreisNullAb`, `lehntNegativenPreisAb` |
| Kleinster erlaubter Preis 0.01 | `ProductServiceTest.erlaubtKleinstmoeglichenPreis` |
| Fehlender Preis | `ProductServiceTest.lehntFehlendenPreisAb` |
| Leerer Produktname, doppelter Name | `ProductServiceTest.lehntLeerenNamenAb`, `lehntDoppeltenNamenAb` |
| Produkt behält beim Ändern seinen eigenen Namen | `ProductServiceTest.erlaubtGleichbleibendenNamen` |
| Unbekannte Id beim Lesen und Löschen | `ProductServiceTest.meldetUnbekannteId`, `meldetUnbekannteIdBeimLoeschen` |
| Preis bleibt exakt, keine Fliesskomma-Ungenauigkeit | `ProductControllerIntegrationTest.behaeltDenGenauenPreis` |
| Leerer Warenkorb, Summe 0.00 | `CartTest.leererWarenkorbHatSummeNull` |
| Menge 0 und negative Menge | `CartTest.lehntMengeNullAb`, `lehntNegativeMengeAb` |
| Fehlende Menge im Körper | `CartServiceTest.lehntFehlendeMengeAb` |
| Gleiches Produkt zweimal: Menge erhöhen statt zweite Position | `CartTest.gleichesProduktErhoehtDieMenge` |
| Geänderter Katalogpreis wird übernommen | `CartTest.uebernimmtNeuenPreis` |
| Rundung auf zwei Nachkommastellen | `CartTest.summeHatZweiNachkommastellen` |
| Position entfernen, die nicht im Warenkorb liegt | `CartTest.meldetNichtVorhandenePosition` |
| Produkt im Katalog nicht vorhanden | `CartServiceTest.lehntUnbekanntesProduktAb` |
| Menge 0 fragt den Katalog gar nicht erst | `CartServiceTest.lehntMengeNullAbOhneKatalogaufruf` |
| Katalog fällt aus: Warenkorb bleibt unverändert | `CartServiceTest.aenderNichtsWennDerKatalogAusfaellt` |
| Warenkorb kommt nach dem Laden vollständig zurück | `CartControllerIntegrationTest.liestGespeichertenWarenkorb` |

### Test für den Fallback des Circuit Breakers

`ProductCatalogCircuitBreakerTest` ersetzt den `product-service` durch einen
WireMock-Server, der mit 500 antwortet. Geprüft wird dreierlei:

1. Der Fallback antwortet mit 503 und einer verständlichen Meldung, nicht mit
   einem erfundenen Ersatzpreis.
2. Der Kreis wechselt nach `OPEN`.
3. **Danach geht gar kein Aufruf mehr hinaus.** Der Beweis steht in
   `PRODUCT_SERVICE.verify(2, getRequestedFor(...))`: WireMock hat genau zwei
   Anfragen gesehen, obwohl dreimal aufgerufen wurde. Genau das ist der Zweck
   eines Circuit Breakers.

Ein dritter Test prüft die Gegenrichtung: Vier Aufrufe auf ein **unbekanntes**
Produkt lassen den Kreis geschlossen. Ein 404 ist eine gültige Antwort, kein
Ausfall. Ohne die Zeile `ignoreExceptions` in der Konfiguration würden ein paar
Tippfehler in Produkt-Ids den ganzen Katalog lahmlegen.

### Gegenprobe im laufenden System

Am 17.12.2026 zusätzlich von Hand geprüft: `docker compose stop
product-service`, danach sechsmal ein Produkt in den Warenkorb gelegt.

| Versuch | Antwort | Dauer |
|---|---|---|
| 1 | 503 | rund 10 s (Zeitüberschreitung) |
| 2 bis 6 | 503 | rund 0,005 s (Fallback, Kreis offen) |

Der Warenkorb blieb dabei unverändert bei zwei Positionen und 49.80. Nach
`docker compose start product-service` und dem Ablauf der Wartezeit schloss
sich der Kreis selbstständig: Der nächste Aufruf lieferte wieder 200, der
Warenkorb hatte danach drei Positionen und 69.30.

## Gegenprobe mit absichtlichem Fehler

Der Auftrag verlangt, einen Fehler einzubauen und zu prüfen, dass mindestens
ein Test rot wird.

**Eingebauter Fehler:** In `CartItem.zwischensumme()` wurde
`unitPrice.multiply(BigDecimal.valueOf(quantity))` durch `unitPrice` ersetzt,
die Menge also ignoriert.

**Ergebnis: BUILD FAILURE.** 6 von 31 Tests im `cart-service` wurden rot, und
zwar auf allen drei Ebenen:

```
CartTest.summeEinerPosition
CartTest.summeMehrererPositionen
CartTest.summeHatZweiNachkommastellen
CartServiceTest.fuegtProduktAusDemKatalogHinzu
CartControllerIntegrationTest.legtZweiProdukteInDenWarenkorb
  JSON path "$.total" expected:<49.8> but was:<36.9>
CartControllerIntegrationTest.liestGespeichertenWarenkorb
  JSON path "$.total" expected:<38.7> but was:<12.9>
```

Dass der Fehler sowohl im Unit-Test als auch im Integrationstest auffällt, ist
der eigentliche Punkt: Eine einzige falsche Zeile in der Rechnung schlägt bis
zur HTTP-Antwort durch.

Der Fehler wurde danach vollständig entfernt und erneut geprüft: 31 Tests
grün, BUILD SUCCESS. Im Code ist kein Rest davon übrig.

## Abdeckungsbericht mit JaCoCo

Der Bericht entsteht bei jedem `./mvnw verify` und liegt pro Service unter
`<service>/target/site/jacoco/index.html`.

```bash
./mvnw clean verify && open cart-service/target/site/jacoco/index.html
```

Stand 17.12.2026, Abdeckung der Instruktionen:

| Service | Abdeckung | Abgedeckt / Total |
|---|---|---|
| `cart-service` | 99 % | 511 / 516 |
| `product-service` | 82 % | 344 / 416 |
| `api-gateway` | 80 % | 20 / 25 |
| `eureka-server` | 37 % | 3 / 8 |

Zur Einordnung: Beim `eureka-server` und beim `api-gateway` gibt es praktisch
keinen eigenen Code — die Arbeit machen Annotationen und Konfiguration. Was
dort zählt, prüfen die Integrationstests, nicht die Prozentzahl. Beim
`product-service` fehlen vor allem die Demodaten und ein paar
Swagger-Beschriftungen.

Eine hohe Zahl allein sagt wenig. Ein Test ohne Assertion erzeugt ebenfalls
Abdeckung. Darum ist uns die Gegenprobe wichtiger als die Prozentzahl.

## Mit KI entstandene Teile und ihre Prüfung

Wir arbeiten mit Claude Code als Agent. Entstanden ist damit in Woche 14:

| Teil | Wie geprüft |
|---|---|
| `ProductService` (Preis- und Namensregeln) | Test zuerst geschrieben, roter Lauf belegt (13 Tests: 8 Failures, 5 Errors), danach umgesetzt |
| `Cart` (Mengen und Summen) | Test zuerst geschrieben, roter Lauf belegt (12 Tests: 2 Failures, 10 Errors), danach umgesetzt. Zusätzlich Gegenprobe mit absichtlichem Fehler |
| `ProductCatalog` mit Circuit Breaker | Eigener Fehlerfall-Test mit WireMock plus Gegenprobe im laufenden System mit gestopptem `product-service` |
| Routing im Gateway | Vier WireMock-Server, einer pro Service; jeder antwortet mit seinem Namen. Landet eine Anfrage beim falschen Server, fällt es auf |
| Docker Compose und Dockerfiles | Stack gestartet, alle sieben Container oben, Durchstich über das Gateway von Hand geprüft |

Zwei Dinge sind dabei zuerst schiefgegangen, beide erst beim Starten sichtbar:

1. In `docker-compose.yml` stand bei Kafka `KAFKA_LISTENERS:
   PLAINTEXT://0.0.0.0:9092`. Kafka lehnt `0.0.0.0` als angekündigte Adresse
   ab und startet gar nicht. Richtig ist `PLAINTEXT://:9092` ohne Hostnamen.
2. Ein altes Docker-Volume aus einem früheren Lauf enthielt noch eine
   PostgreSQL mit anderem Passwort. PostgreSQL übernimmt `POSTGRES_PASSWORD`
   nur beim allerersten Start auf leerem Verzeichnis. Behoben mit
   `docker compose down -v`.

Beides hätte kein Unit-Test gefunden — dafür braucht es den echten Start.

## Wie wir KI-Code prüfen

Die Regeln dazu stehen in [arbeitsweise.md](arbeitsweise.md). Kurz:

- Bei Fachlogik zuerst der Test, und er muss vorher rot sein.
- Jede Assertion lesen wir selbst. Ein Test ohne sinnvolle Assertion oder einer,
  der nur Mocks prüft, zählt für uns nicht.
- Ändert jemand einen bestehenden Test, damit er grün wird, steht die
  Begründung in der Commit-Nachricht und hier in dieser Datei.
- Zur Gegenprobe bauen wir absichtlich einen Fehler ein. Wird kein Test rot,
  fehlt ein Test.

## Tests ausführen

Ein Befehl startet alle Tests aller Services:

```bash
./mvnw clean verify
```

Nur ein Service:

```bash
./mvnw -pl cart-service verify
```

Docker muss laufen, weil die Integrationstests echte Datenbanken in
Containern starten. Bei Colima zusätzlich:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock" && export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

Der End-to-End-Test braucht die laufende Anwendung und bekommt in Woche 16
einen eigenen Befehl.

## Offene Punkte

- Tests für `order-service` und `inventory-service` (Wellington, Woche 14)
- Test für den Kafka-Producer und -Consumer (Wellington, Woche 14)
- Tests für die geschützten Endpunkte (Woche 15)
- End-to-End-Test für den Bestelldurchlauf (Woche 16)
