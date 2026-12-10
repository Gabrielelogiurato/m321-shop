# Teststrategie und Testdokumentation

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington.

Stand: 10.12.2026.

## Grundsatz

Code ohne Test gilt als ungeprueft. Fuer Fachlogik schreiben wir zuerst den
Test, lassen ihn rot laufen und bauen danach die Umsetzung. Wir lesen jede
Assertion selbst; ein Test, der nur Mocks prueft, zaehlt fuer uns nicht.

## Testebenen

| Ebene | Was geprueft wird | Werkzeuge | Wo |
|---|---|---|---|
| Unit | Fachlogik einzeln, ohne Infrastruktur | JUnit 5, AssertJ, Mockito | `CartTest`, `CartServiceTest`, `ProductServiceTest`, `JwtServiceTest` |
| Integration | Controller, Service, Repository und eine echte Datenbank zusammen | `@SpringBootTest`, MockMvc, Testcontainers | `ProductControllerIntegrationTest`, `CartControllerIntegrationTest`, `AuthControllerIntegrationTest` |
| Sicherheit | Geschuetzte Endpunkte mit gueltigem, ungueltigem und fehlendem Token | `@SpringBootTest` mit echtem Port, WireMock als Ersatz fuer die Services | `ProtectedRoutesIntegrationTest` |
| Fehlerfall | Fallback des Circuit Breakers, wenn der Partner-Service ausfaellt | WireMock, Testcontainers | `ProductCatalogCircuitBreakerTest` |
| End-to-End | Ganzer Bestelldurchlauf ueber das Gateway | REST Assured, Awaitility | *noch offen, Modul `e2e-tests`* |

Warum diese Aufteilung: Die Fachlogik (Warenkorbsumme, Preisregeln, Token)
laesst sich ohne Spring pruefen und laeuft deshalb in Millisekunden. Alles, wo
Serialisierung, HTTP-Status oder die Datenbank mitspielen, braucht einen
echten Kontext, sonst testet man an der Wirklichkeit vorbei. Fuer die
Datenbanken benutzen wir Testcontainers statt H2, damit im Test dieselbe
PostgreSQL- und MongoDB-Version laeuft wie im Betrieb.

## Tests ausfuehren

Alle Tests aller Services:

```bash
./mvnw clean verify
```

Nur ein Service:

```bash
./mvnw -f cart-service/pom.xml verify
```

Docker muss laufen, weil die Integrationstests Container starten. Bei Colima
zusaetzlich:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock" && export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

## Ergebnis vom 08.12.2026

Befehl: `./mvnw clean verify`

| Modul | Tests | Ergebnis |
|---|---|---|
| `eureka-server` | 1 | grün |
| `api-gateway` | 31 | grün |
| `product-service` | 17 | grün |
| `cart-service` | 30 | grün |
| **Total** | **79** | **grün** |

## Ergebnis vom 10.12.2026

Derselbe Befehl `./mvnw clean verify` auf dem Stand `a079c67`, erneut
ausgefuehrt, um die Zahlen vom 08.12.2026 zu bestaetigen:

| Modul | Tests | Ergebnis | Dauer |
|---|---|---|---|
| `eureka-server` | 1 | grün | 7,1 s |
| `api-gateway` | 31 | grün | 8,0 s |
| `product-service` | 17 | grün | 44,8 s |
| `cart-service` | 30 | grün | 1 min 1 s |
| **Total** | **79** | **BUILD SUCCESS** | 2 min 2 s |

Umgebung: macOS auf Apple Silicon, Java 17 (Temurin 17.0.20), Docker ueber
Colima 29.5.2.

### Handprobe am laufenden System

Zusaetzlich zu den automatischen Tests am 10.12.2026 mit `curl` gegen das
gestartete Gateway geprueft:

| Aufruf | Erwartung | Gemessen |
|---|---|---|
| `GET /products` ohne Token | 200 | 200 |
| `GET /carts/anna` ohne Token | 401 | 401 |
| `GET /carts/anna` mit erfundenem Token | 401 | 401 |
| `GET /carts/anna` als `anna` | 200 | 200 |
| `GET /carts/bruno` als `anna` | 403 | 403 |
| `PUT /inventory/1` als `anna` | 403 | 403 |
| `PUT /inventory/1` als `admin` | 200 | 200 |
| `GET /orders` ohne Token | 401 | 401 |
| `GET /orders` als `anna` | 200 | 200 |
| `GET /auth/me` als `admin` | Rollen `ADMIN`, `CUSTOMER` | `{"username":"admin","roles":["ADMIN","CUSTOMER"]}` |

Das ist dieselbe Matrix, die `ProtectedRoutesIntegrationTest` automatisch
prueft — hier aber ueber das echte Gateway im Docker-Netz statt im Testkontext.

## Abgedeckte Grenz- und Fehlerfaelle

| Fall | Test |
|---|---|
| Leerer Warenkorb, Summe 0.00 | `CartTest.leererWarenkorbHatSummeNull` |
| Menge 0 | `CartTest.lehntMengeNullAb`, `CartServiceTest.lehntMengeNullAbOhneKatalogaufruf` |
| Negative Menge | `CartTest.lehntNegativeMengeAb` |
| Gleiches Produkt zweimal: Menge addieren statt zweite Position | `CartTest.gleichesProduktErhoehtDieMenge` |
| Rundung auf zwei Nachkommastellen | `CartTest.summeHatZweiNachkommastellen` |
| Produkt im Katalog nicht vorhanden | `CartServiceTest.lehntUnbekanntesProduktAb`, `CartControllerIntegrationTest.liefert404FuerUnbekanntesProdukt` |
| Position entfernen, die nicht im Warenkorb liegt | `CartServiceTest.meldetNichtVorhandenePosition` |
| Preis 0.00 und negativer Preis | `ProductServiceTest.lehntPreisNullAb`, `lehntNegativenPreisAb` |
| Kleinster erlaubter Preis 0.01 | `ProductServiceTest.erlaubtKleinstmoeglichenPreis` |
| Leerer Produktname, doppelter Produktname | `ProductServiceTest.lehntLeerenNamenAb`, `lehntDoppeltenNamenAb` |
| Unbekannte Produkt-Id beim Lesen und Loeschen | `ProductServiceTest.meldetUnbekannteId`, `meldetUnbekannteIdBeimLoeschen` |
| Produktkatalog faellt aus: Warenkorb bleibt unveraendert | `CartServiceTest.aenderNichtsWennDerKatalogAusfaellt` |

## Tests fuer die geschuetzten Endpunkte

Der Auftrag verlangt fuer geschuetzte Endpunkte die drei Faelle gueltiges,
ungueltiges und fehlendes Token. Alle drei sind abgedeckt:

| Fall | Test | Erwartung |
|---|---|---|
| Gueltiges Token | `AuthControllerIntegrationTest.liefertBenutzerMitGueltigemToken` | 200 |
| Gar kein Token | `AuthControllerIntegrationTest.lehntFehlendesTokenAb` | 401 |
| Erfundenes Token | `AuthControllerIntegrationTest.lehntUngueltigesTokenAb` | 401 |
| Abgelaufenes Token | `AuthControllerIntegrationTest.lehntAbgelaufenesTokenAb` | 401 |
| Token ohne das Wort `Bearer` | `AuthControllerIntegrationTest.lehntTokenOhneBearerAb` | 401 |
| Falsches Passwort | `AuthControllerIntegrationTest.lehntFalschesPasswortAb` | 401, gleiche Meldung wie bei unbekanntem Benutzer |
| Unbekannter Benutzer | `AuthControllerIntegrationTest.lehntUnbekanntenBenutzerAb` | 401 |
| Leeres Passwort | `AuthControllerIntegrationTest.lehntLeeresPasswortAb` | 400 |
| Token mit fremder Signatur | `JwtServiceTest.lehntFremdeSignaturAb` | abgelehnt |
| Token eines fremden Ausstellers | `JwtServiceTest.lehntFremdenAusstellerAb` | abgelehnt |
| Katalog lesen ohne Token | `ProtectedRoutesIntegrationTest.katalogIstOeffentlich` | 200 |
| Katalog aendern ohne Token | `ProtectedRoutesIntegrationTest.katalogAendernBrauchtToken` | 401 |
| Katalog aendern als Kundin | `ProtectedRoutesIntegrationTest.kundinDarfKatalogNichtAendern` | 403 |
| Katalog aendern als Admin | `ProtectedRoutesIntegrationTest.adminDarfKatalogAendern` | 200 |
| Eigener Warenkorb | `ProtectedRoutesIntegrationTest.eigenerWarenkorbIstErlaubt` | 200 |
| Fremder Warenkorb | `ProtectedRoutesIntegrationTest.fremderWarenkorbIstVerboten` | 403 |
| Fremder Warenkorb als Admin | `ProtectedRoutesIntegrationTest.adminDarfJedenWarenkorbOeffnen` | 200 |
| Selbst gesetzte `X-User-Id` | `ProtectedRoutesIntegrationTest.verwirftGefaelschteBenutzerId` | wird verworfen, kommt beim Service nicht an |
| Weitergabe der Identitaet | `ProtectedRoutesIntegrationTest.gibtBenutzerAnDenServiceWeiter` | `X-User-Id: anna` beim Service |
| Lagerbestand aendern | `ProtectedRoutesIntegrationTest.lagerAendernNurAlsAdmin` | 403 als Kundin, 200 als Admin |

Der Unterschied zwischen 401 und 403 ist Absicht und wird geprueft: 401 heisst
"nicht angemeldet", 403 heisst "angemeldet, aber nicht berechtigt".

## Test fuer den Fallback des Circuit Breakers

`ProductCatalogCircuitBreakerTest` ersetzt den `product-service` durch einen
WireMock-Server, der mit 500 antwortet. Geprueft wird:

1. Der Fallback antwortet mit 503 und einer verstaendlichen Meldung.
2. Der Kreis wechselt nach `OPEN`.
3. **Nach dem Oeffnen geht gar kein Aufruf mehr hinaus.** Geprueft mit
   `PRODUCT_SERVICE.verify(2, getRequestedFor(...))`: WireMock hat genau zwei
   Anfragen gesehen, obwohl dreimal aufgerufen wurde. Genau das ist der Zweck
   eines Circuit Breakers.
4. Der Warenkorb wurde durch den Ausfall nicht veraendert.
5. Ein 404 vom Katalog oeffnet den Kreis **nicht**
   (`unbekanntesProduktOeffnetDenKreisNicht`).

### Gegenprobe im laufenden System

Zusaetzlich zum automatischen Test am 08.12.2026 von Hand geprueft:
`docker compose stop product-service`, danach sechsmal ein Produkt in den
Warenkorb gelegt.

| Versuch | Antwort | Dauer |
|---|---|---|
| 1 bis 3 | 503 | je rund 10 s (Zeitueberschreitung) |
| 4 bis 6 | 503 | je rund 0,008 s (Fallback, Kreis offen) |

`GET /actuator/circuitbreakers` im `cart-service` meldete danach
`state: OPEN`, `failureRate: 75.0%`, `notPermittedCalls: 3`.

Nach `docker compose start product-service` und dem Ablauf von
`waitDurationInOpenState` schloss sich der Kreis selbststaendig wieder:
Die naechsten drei Aufrufe lieferten 200, der Zustand war wieder `CLOSED`.
Dabei zeigte sich auch im laufenden System, dass dasselbe Produkt die Menge
erhoeht statt eine zweite Position anzulegen (24.50, 49.00, 73.50).

## Gegenprobe mit absichtlichem Fehler

Der Auftrag verlangt, einen Fehler einzubauen und zu pruefen, dass mindestens
ein Test rot wird.

**Eingebauter Fehler:** In `CartItem.zwischensumme()` wurde
`unitPrice.multiply(BigDecimal.valueOf(quantity))` durch `unitPrice` ersetzt,
die Menge also ignoriert.

**Ergebnis:** 7 von 30 Tests im `cart-service` wurden rot, auf allen drei
Ebenen:

```
CartTest.summeEinerPosition
CartTest.summeMehrererPositionen
CartTest.summeHatZweiNachkommastellen
CartTest.gleichesProduktErhoehtDieMenge
CartTest.uebernimmtNeuenPreis
CartServiceTest.fuegtProduktAusDemKatalogHinzu
CartControllerIntegrationTest.legtZweiProdukteInDenWarenkorb
  JSON path "$.total" expected:<25.8> but was:<12.9>
```

Der Fehler wurde danach wieder entfernt, alle 30 Tests sind wieder grün.

### Zweite Gegenprobe am 10.12.2026: die Besitzregel des Warenkorbs

Die erste Gegenprobe traf die Fachlogik. Fuer die Woche der Authentisierung
brauchte es eine, die die **Sicherheitsregeln** trifft.

**Eingebauter Fehler:** In `CartOwnerAuthorizationManager.check()` wurde

```java
return new AuthorizationDecision(istAdmin || istEigenerWarenkorb);
```

durch `return new AuthorizationDecision(true);` ersetzt. Damit darf jeder
jeden Warenkorb oeffnen, auch ohne Anmeldung.

**Ergebnis:** 3 von 31 Tests im `api-gateway` wurden rot, BUILD FAILURE:

```
ProtectedRoutesIntegrationTest.fremderWarenkorbIstVerboten
  expected: 403 FORBIDDEN but was: 200 OK
ProtectedRoutesIntegrationTest.warenkorbBrauchtToken
  expected: 401 UNAUTHORIZED but was: 200 OK
ProtectedRoutesIntegrationTest.warenkorbMitUngueltigemTokenAbgewiesen
```

Bemerkenswert daran: Die Regel ist eine einzige Zeile, und sie haelt gleich
drei verschiedene Faelle auseinander — kein Token, ungueltiges Token, fremder
Warenkorb. Faellt sie weg, faellt alles drei weg.

Der Fehler wurde zurueckgenommen, danach wieder alle 31 Tests gruen,
BUILD SUCCESS.

## Mit KI entstandene Teile und ihre Pruefung

Wir arbeiten mit einem KI-Agenten (Claude Code). Entstanden ist damit:

| Teil | Wie geprueft |
|---|---|
| Warenkorb-Fachlogik (`Cart`, `CartService`) | Test zuerst geschrieben, roter Lauf belegt (12 Tests: 2 Failures, 10 Errors), danach umgesetzt. Zusaetzlich Gegenprobe mit absichtlichem Fehler. |
| Produktkatalog-Fachlogik (`ProductService`) | Test zuerst geschrieben, roter Lauf belegt (11 Tests: 7 Failures, 4 Errors), danach umgesetzt. |
| JWT und Security-Konfiguration | 8 Unit-Tests zum Token plus 23 Integrationstests zu den geschuetzten Endpunkten. Zusaetzlich von Hand gegen das laufende System geprueft (401, 403, 200). |
| Circuit Breaker und Fallback | Eigener Fehlerfall-Test mit WireMock plus Gegenprobe im laufenden System mit gestopptem `product-service`. |
| Docker Compose und Dockerfiles | Stack gestartet und ein vollstaendiger Durchstich ueber das Gateway geprueft. |

Zwei Dinge hat der Agent zuerst falsch gemacht, beide wurden erst durch Tests
sichtbar:

1. Das Feld `items` in `Cart` war `final`. Spring Data MongoDB konnte es beim
   Laden nicht befuellen, der Warenkorb kam leer zurueck. Drei
   Integrationstests wurden rot. Ohne Integrationstest gegen eine echte
   MongoDB waere das erst im Betrieb aufgefallen.
2. Im Gateway wurde ein abgewiesener Zugriff intern auf `/error` umgeleitet.
   Weil `/error` ebenfalls geprueft wurde, kam statt 403 ein 401 heraus. Drei
   Sicherheitstests wurden rot. Behoben mit
   `dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()`.

## Geaenderte Tests und Begruendung

| Test | Aenderung | Begruendung |
|---|---|---|
| `EurekaServerApplicationTests` | Assertion von `<applications>` auf `"applications"` und `"application":[]` umgestellt | Die Annahme im Test war falsch: Eureka antwortet auf `/eureka/apps` mit JSON, nicht mit XML. Die Assertion ist nach der Aenderung nicht schwaecher, sie prueft weiterhin, dass die Registry eine Anwendungsliste ausliefert. |
| `ProductServiceTest.lehntDoppeltenNamenAb` | Mockito-Stub von `findByNameIgnoreCase("Kabel")` auf `("kabel")` umgestellt | Der Stub passte nicht zum Aufruf: Der Service sucht mit dem getrimmten Eingabenamen. Der geprueft Fall (doppelter Name wird abgelehnt) ist unveraendert. |

Kein Test wurde abgeschwaecht, um gruen zu werden.

## Bestelldurchlauf als Testfall

Grundlage fuer den spaeteren End-to-End-Test.

**Vorbedingung:** Die Anwendung laeuft per `docker compose up`. Im Katalog
liegt das Produkt "USB-C Kabel" zu 12.90. Im Lager sind 10 Stueck.

**Eingabe:**

1. `POST /auth/login` mit `anna` / `anna123` → Token
2. `POST /carts/anna/items` mit `{"productId": 1, "quantity": 2}`
3. `POST /orders` mit dem Token von Anna

**Erwartetes Ergebnis:**

| Service | Was danach stimmen muss |
|---|---|
| `cart-service` | Vor der Bestellung: eine Position, Menge 2, Summe 25.80. Nach der Bestellung: Warenkorb leer, Summe 0.00. |
| `order-service` | Eine Bestellung fuer `anna` mit einer Position, Menge 2, Gesamtbetrag 25.80, Status `NEU`. |
| `inventory-service` | Eine Reservierung zur Bestell-Id mit Menge 2. Verfuegbarer Bestand sinkt von 10 auf 8. |

**Besonderheit:** Die Reservierung laeuft ueber Kafka und kommt verzoegert an.
Der Test wartet mit Awaitility (`await().atMost(10, SECONDS).untilAsserted(...)`),
nicht mit `Thread.sleep`.

**Grenzfaelle fuer den End-to-End-Test:**

- Bestellung bei leerem Warenkorb → 400, keine Bestellung entsteht
- Bestellung ohne Token → 401
- Menge groesser als der Bestand → Reservierung schlaegt fehl, Bestellung geht auf Status `ABGELEHNT`

## Abdeckungsbericht mit JaCoCo

Der Bericht entsteht bei jedem `./mvnw verify` und liegt pro Service unter
`<service>/target/site/jacoco/index.html`.

```bash
./mvnw clean verify && open product-service/target/site/jacoco/index.html
```

Stand 08.12.2026, Abdeckung der Instruktionen:

| Service | Abdeckung | Abgedeckt / Total |
|---|---|---|
| `api-gateway` | 95 % | 782 / 819 |
| `cart-service` | 98 % | 479 / 484 |
| `product-service` | 80 % | 320 / 396 |
| `eureka-server` | 37 % | 3 / 8 |

Zur Einordnung: Beim `eureka-server` gibt es praktisch keinen eigenen Code,
die acht Instruktionen sind die `main`-Methode und die Klassendeklaration.
Die Zahl sagt dort nichts aus. Im `product-service` fehlen vor allem die
Zweige von `update` und `delete` im Controller sowie der `DemoDataLoader`,
der im Testprofil abgeschaltet ist.

Die Zahlen fuer `order-service` und `inventory-service` kommen dazu, sobald
die Services umgesetzt sind.

## Offene Punkte

- End-to-End-Test fuer den Bestelldurchlauf (Modul `e2e-tests`)
- Unit- und Integrationstests fuer `order-service` und `inventory-service`
- Test fuer den Kafka-Producer und -Consumer
- JaCoCo-Zahlen in dieser Datei nachtragen

Die ersten drei Punkte liegen bei Wellington und sind in seinem Teil bereits
umgesetzt. Sie erscheinen hier erst, wenn sein Pull Request gemerged ist.
