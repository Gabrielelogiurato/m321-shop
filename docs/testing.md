# Teststrategie und Testfälle

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington Dias Santos.

Stand: Woche 16, 01.01.2027.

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
| Sicherheit | Geschützte Endpunkte mit gültigem, ungültigem, fehlendem und abgelaufenem Token | `@SpringBootTest` mit echtem Port, WireMock als Ersatz für die Services | `ProtectedRoutesIntegrationTest` |
| End-to-End | Der ganze Bestelldurchlauf über das Gateway | REST Assured, Awaitility | `BestelldurchlaufE2ETest`, 7 Tests |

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
| `eureka-server` | 1 | grün | 6,2 s |
| `api-gateway` | 8 | grün | 5,7 s |
| `product-service` | 21 | grün | 5,9 s |
| `cart-service` | 31 | grün | 8,0 s |
| `order-service` | 48 | grün | 10,6 s |
| `inventory-service` | 31 | grün | 13,2 s |
| **Total** | **140** | **BUILD SUCCESS** | |

### Test zuerst: die roten Läufe

Für die beiden Kernstücke der Fachlogik haben wir zuerst den Test geschrieben
und ihn rot laufen lassen, bevor eine Zeile Umsetzung entstand. Ohne diesen
roten Lauf wüssten wir nicht, ob der Test überhaupt etwas prüft.

| Fachlogik | Roter Lauf | Nach der Umsetzung |
|---|---|---|
| `ProductService` (Preis- und Namensregeln) | 13 Tests: 8 Failures, 5 Errors | 13 grün |
| `Cart` (Mengen und Summen) | 12 Tests: 2 Failures, 10 Errors | 12 grün |
| `Order` und `OrderStatus` (Summe, Statuswechsel) | 28 Tests: 1 Failure, 25 Errors | 28 grün |
| `Stock` (Buchungsregeln des Lagers) | 12 Tests: 4 Failures, 8 Errors | 12 grün |
| `ReservationService` (Reservierung, Idempotenz) | 8 Tests: 1 Failure, 7 Errors | 8 grün |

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
| Bestellen mit leerem Warenkorb | `OrderServiceTest.lehntLeerenWarenkorbAb` |
| `cart-service` fällt aus: keine Bestellung, kein Ereignis | `OrderServiceTest.legtKeineBestellungAnWennDerWarenkorbAusfaellt` |
| Fremde Bestellung lesen | `OrderServiceTest.verweigertFremdeBestellung` |
| Alle verbotenen Statuswechsel | `OrderStatusTest.verboteneUebergaenge` (11 Fälle) |
| Aus einem Endstatus führt kein Weg heraus | `OrderStatusTest.ausEinemEndstatusGehtNichtsMehr` |
| Lagerbestand reicht nicht: nichts wird gebucht | `ReservationServiceTest.reserviertNichtsWennDerBestandNichtReicht` |
| Dasselbe Produkt mehrfach in einer Bestellung | `ReservationServiceTest.rechnetDasselbeProduktZusammen` |
| Dieselbe Kafka-Nachricht zweimal | `ReservationServiceTest.verarbeitetDieselbeNachrichtNurEinmal`, `OrderEventListenerIntegrationTest.verarbeitetDieselbeNachrichtNurEinmal` |
| Genau der ganze Bestand reservierbar, einer mehr nicht | `StockTest.erlaubtGenauDenGanzenBestand`, `lehntZuGrosseMengeAb` |
| Mehr freigeben als reserviert ist | `StockTest.lehntZuVielFreigebenAb` |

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

### Bestelldurchlauf im laufenden System

Am 17.12.2026 wurde der Testfall von Woche 13 mit `curl` gegen den
gestarteten Stack durchgespielt — alle zwölf Container, echte Datenbanken,
echtes Kafka. Alle Aufrufe gingen über das Gateway auf Port 8080.

| Schritt | Erwartet | Gemessen |
|---|---|---|
| Lagerbestand Produkt 1 vorher | 50 verfügbar, 0 reserviert | 50 / 0, gesamt 50 |
| Kabel, Menge 2 in den Warenkorb | Summe 25.80 | 25.80 |
| Bestellung abschicken | Status `NEU`, Betrag 25.80 | Bestellung 1, `NEU`, 25.80 |
| Warenkorb danach | leer | 0 Positionen, Summe 0.00 |
| Reservierung über Kafka | `ERFOLGREICH`, Menge 2 | `ERFOLGREICH`, Menge 2 |
| Lagerbestand nachher | 48 verfügbar, 2 reserviert, gesamt 50 | 48 / 2, gesamt 50 |

Das ist genau der Testfall, den wir in Woche 13 aufgeschrieben haben. In
Woche 16 wird daraus der automatische End-to-End-Test.

Dazu die Grenzfälle am laufenden System:

| Aufruf | Erwartet | Gemessen |
|---|---|---|
| Bestellen mit leerem Warenkorb | 400 | 400 |
| `anna` liest ihre eigene Bestellung | 200 | 200 |
| `bruno` liest Annas Bestellung | 403 | 403 |
| Statuswechsel `NEU` → `BEZAHLT` | 200 | 200 |
| Statuswechsel `BEZAHLT` → `NEU` | 400 | 400 |
| 40 Stück bestellen, 30 im Lager | Reservierung `ABGELEHNT`, Bestand unverändert | `ABGELEHNT`, 30 verfügbar, 0 reserviert |

Der letzte Fall ist der wichtigste: Die Bestellung selbst entsteht, nur die
Reservierung wird abgelehnt. Das ist Absicht — die beiden Services sind über
Kafka entkoppelt, und der Kunde soll nicht warten, bis das Lager geantwortet
hat.

**Eine Beobachtung aus dem ersten Versuch:** Unmittelbar nach dem Start
lieferte `GET /inventory/1` noch 500. Die Services hatten sich zwar bei
Eureka angemeldet, aber das Gateway kannte sie noch nicht. Rund eine Minute
später lief derselbe Aufruf. Für den End-to-End-Test in Woche 16 heisst das:
Er muss am Anfang warten, bis die Anwendung bereit ist, statt sofort
loszulegen.

## Ergebnis vom 29.12.2026 (Woche 15)

Befehl: `./mvnw clean verify`

| Modul | Tests | Ergebnis | Dauer |
|---|---|---|---|
| `eureka-server` | 1 | grün | 6,3 s |
| **`api-gateway`** | **45** | **grün** | 10,4 s |
| `product-service` | 21 | grün | 6,1 s |
| `cart-service` | 31 | grün | 8,0 s |
| **`order-service`** | **54** | **grün** | 10,7 s |
| **`inventory-service`** | **43** | **grün** | 13,3 s |
| **Total** | **195** | **BUILD SUCCESS** | |

Der ganze Zuwachs dieser Woche betrifft die Authentisierung: das Gateway von
8 auf 45 Tests, der `order-service` von 48 auf 54, der `inventory-service`
von 31 auf 43.

### Test zuerst

| Fachlogik | Roter Lauf | Nach der Umsetzung |
|---|---|---|
| `JwtService` (ausstellen und prüfen) | 11 Tests: 11 Errors | 11 grün |

Die Rollenprüfung im `inventory-service` (`Rollen`) entstand zusammen mit
ihren 8 Tests; sie ist klein genug, dass sich ein eigener roter Lauf nicht
lohnte. Geprüft wurde sie dafür mit einer Gegenprobe, siehe unten.

Damit sich ein **abgelaufenes** Token prüfen lässt, bekommt `JwtService` eine
`Clock` von aussen. So lässt sich im Test die Zeit vorstellen, statt
tatsächlich eine Stunde zu warten. Ein Test, der echte Zeit abwartet, wäre
entweder langsam oder unzuverlässig.

### Tests für die geschützten Endpunkte

Der Auftrag verlangt für geschützte Endpunkte die Fälle gültiges, ungültiges
und fehlendes Token. Alle drei sind abgedeckt, dazu das abgelaufene:

| Fall | Test | Erwartung |
|---|---|---|
| Gültiges Token | `AuthControllerIntegrationTest.liefertEigeneIdentitaet` | 200 |
| Gar kein Token | `AuthControllerIntegrationTest.lehntFehlendesTokenAb` | 401 |
| Erfundenes Token | `AuthControllerIntegrationTest.lehntUngueltigesTokenAb` | 401 |
| **Abgelaufenes Token** | `AuthControllerIntegrationTest.lehntAbgelaufenesTokenAb` | 401 |
| Token ohne das Wort `Bearer` | `AuthControllerIntegrationTest.lehntTokenOhneBearerAb` | 401 |
| Token mit fremder Signatur | `AuthControllerIntegrationTest.lehntFremdeSignaturAb`, `JwtServiceTest.lehntFremdeSignaturAb` | abgelehnt |
| Token eines fremden Ausstellers | `JwtServiceTest.lehntFremdenAusstellerAb` | abgelehnt |
| Nachträglich verändertes Token | `JwtServiceTest.lehntVeraendertesTokenAb` | abgelehnt |
| Kurz vor Ablauf | `JwtServiceTest.akzeptiertTokenKurzVorAblauf` | gilt noch |
| Falsches Passwort | `AuthControllerIntegrationTest.lehntFalschesPasswortAb` | 401 |
| Unbekannter Benutzer | `AuthControllerIntegrationTest.verraetKeineBenutzernamen` | 401, gleiche Meldung wie bei falschem Passwort |
| Leeres Passwort | `AuthControllerIntegrationTest.lehntLeeresPasswortAb` | 400 |
| Katalog lesen ohne Token | `ProtectedRoutesIntegrationTest.katalogIstOeffentlich` | 200 |
| Katalog ändern ohne Token | `ProtectedRoutesIntegrationTest.katalogAendernBrauchtToken` | 401 |
| Katalog ändern als Kundin | `ProtectedRoutesIntegrationTest.kundinDarfKatalogNichtAendern` | 403 |
| Katalog ändern als Admin | `ProtectedRoutesIntegrationTest.adminDarfKatalogAendern` | 200 |
| Eigener Warenkorb | `ProtectedRoutesIntegrationTest.eigenerWarenkorbIstErlaubt` | 200 |
| Fremder Warenkorb | `ProtectedRoutesIntegrationTest.fremderWarenkorbIstVerboten` | 403 |
| Fremder Warenkorb, Unterpfad | `ProtectedRoutesIntegrationTest.fremderWarenkorbAuchInUnterpfaden` | 403 |
| Fremder Warenkorb als Admin | `ProtectedRoutesIntegrationTest.adminDarfJedenWarenkorbOeffnen` | 200 |
| Lagerbestand ändern | `ProtectedRoutesIntegrationTest.lagerAendernNurAlsAdmin` | 403 als Kundin, 200 als Admin |
| Weitergabe der Identität | `ProtectedRoutesIntegrationTest.gibtBenutzerAnDenServiceWeiter` | `X-User-Id: anna` beim Service |
| Selbst gesetzte `X-User-Id` | `ProtectedRoutesIntegrationTest.verwirftGefaelschteBenutzerId` | wird verworfen |
| Selbst gesetzte `X-User-Id` auf offenem Pfad | `ProtectedRoutesIntegrationTest.ohneAnmeldungKeineBenutzerId` | wird entfernt |

Der Unterschied zwischen **401 und 403** ist Absicht und wird geprüft: 401
heisst «nicht angemeldet», 403 heisst «angemeldet, aber nicht berechtigt».

### Tests der geschützten Endpunkte in den Services

Das Gateway ist der Türsteher — aber die Services müssen die geprüfte
Identität auch richtig benutzen. Dafür gibt es eigene Tests:

| Fall | Test | Erwartung |
|---|---|---|
| Benutzer kommt aus der Kopfzeile, nicht aus dem Körper | `OrderControllerIntegrationTest.benutzerKommtAusDerKopfzeileNichtAusDemKoerper` | Bestellung gehört dem Namen aus `X-User-Id` |
| Fehlende `X-User-Id` | `OrderControllerIntegrationTest.ohneKopfzeileUngueltig` | 400 |
| Leere `X-User-Id` | `OrderControllerIntegrationTest.leereKopfzeileLegtNichtsAn` | 400, der `cart-service` wird gar nicht erst gefragt |
| Nur Leerzeichen als `X-User-Id` | `OrderControllerIntegrationTest.nurLeerzeichenZaehltNicht` | 400 |
| Fremde Bestellung lesen | `OrderControllerIntegrationTest.einzelneBestellungPrueftDieKopfzeile` | 403, eigene 200 |
| Liste hängt an der Kopfzeile | `OrderControllerIntegrationTest.eigeneBestellungenHaengenAnDerKopfzeile` | Bruno sieht Annas Bestellungen nicht |
| Lagerbestand ändern ohne ADMIN | `InventoryControllerIntegrationTest.ohneAdminKeinSchreiben` | 403, Bestand unverändert |
| Lagerbestand ändern ohne Rollen-Kopfzeile | `InventoryControllerIntegrationTest.ohneKopfzeileKeinSchreiben` | 403 |
| Ähnlich aussehende Rolle | `InventoryControllerIntegrationTest.aehnlicheRolleGenuegtNicht`, `RollenTest.verwechseltKeineAehnlichenRollen` | `ADMINISTRATOR` gilt nicht als `ADMIN` |
| Lesen bleibt offen | `InventoryControllerIntegrationTest.lesenBleibtOffen` | 200 ohne Rollen |

**Warum der `inventory-service` nochmals prüft, obwohl das Gateway es schon
tut.** Das ist eine bewusste Ausnahme von unserer Regel «geprüft wird nur am
Gateway», und sie gilt nur für den einen Endpunkt, der den Lagerbestand
verändert. Der Gedanke ist ein zweites Schloss: Wäre die Routing-Regel im
Gateway einmal falsch oder würde der Service-Port versehentlich
veröffentlicht, bliebe der Bestand trotzdem geschützt. Für die lesenden
Endpunkte verzichten wir darauf — dort kann nichts kaputtgehen.

Nachgewiesen am laufenden System, am Gateway vorbei direkt im Docker-Netz:

| Aufruf an `inventory-service:8084` | Erwartung | Gemessen |
|---|---|---|
| `PUT /inventory/1` ohne Rollen-Kopfzeile | 403 | 403 |
| `PUT /inventory/1` mit `X-User-Roles: CUSTOMER` | 403 | 403 |
| `PUT /inventory/1` mit `X-User-Roles: ADMIN` | 200 | 200 |

### Prüfung am laufenden System

Am 29.12.2026 mit `curl` gegen den gestarteten Stack geprüft. Alle vierzehn
Aufrufe verhielten sich wie erwartet:

| Aufruf | Erwartung | Gemessen |
|---|---|---|
| `GET /products` ohne Token | 200 | 200 |
| `POST /auth/login` falsches Passwort | 401 | 401 |
| `GET /auth/me` ohne / mit Token | 401 / 200 | 401 / 200 |
| `GET /carts/anna` ohne Token | 401 | 401 |
| `GET /carts/anna` erfundenes Token | 401 | 401 |
| `GET /carts/anna` als `anna` | 200 | 200 |
| `GET /carts/bruno` als `anna` | 403 | 403 |
| `GET /carts/bruno` als `admin` | 200 | 200 |
| `POST /products` als `anna` | 403 | 403 |
| `PUT /inventory/1` als `anna` / `admin` | 403 / 200 | 403 / 200 |
| `GET /orders` ohne / mit Token | 401 / 200 | 401 / 200 |

**Der wichtigste Einzelnachweis:** Anna hat bestellt und dabei
`X-User-Id: bruno` und `X-User-Roles: ADMIN` mitgeschickt. Die entstandene
Bestellung gehört trotzdem **anna**. Das Gateway hat die erfundene Identität
verworfen.

## Ergebnis vom 01.01.2027 (Woche 16)

Befehl: `./mvnw clean verify`

| Modul | Tests | Ergebnis | Dauer |
|---|---|---|---|
| `eureka-server` | 1 | grün | 6,2 s |
| **`api-gateway`** | **50** | **grün** | 19,0 s |
| `product-service` | 21 | grün | 6,3 s |
| `cart-service` | 31 | grün | 44,6 s |
| `order-service` | 54 | grün | 11,1 s |
| `inventory-service` | 43 | grün | 13,6 s |
| `e2e-tests` | 7 | übersprungen | — |
| **Total** | **200** | **BUILD SUCCESS** | |

Neu sind 5 Tests im Gateway zum Monitoring. Das Modul `e2e-tests` wird beim
normalen Lauf übersprungen, weil es die gestartete Anwendung braucht —
sonst würde `./mvnw verify` ohne laufenden Stack fehlschlagen. Es wird
ausdrücklich gestartet:

```bash
docker compose up -d
./mvnw -pl e2e-tests test -DskipE2E=false
```

### Test: Messwerte vom öffentlichen Port getrennt

`ActuatorIntegrationTest` prüft die Eigenschaft, auf die es beim Monitoring
sicherheitsmässig ankommt.

| Fall | Test | Erwartung |
|---|---|---|
| Die beiden Ports sind verschieden | `getrennteports` | Management-Port ≠ öffentlicher Port |
| Auf dem öffentlichen Port kein Actuator | `keineMesswerteAufDemOeffentlichenPort` | kein 200 für `/actuator/health` und `/actuator/prometheus` |
| Auf dem Management-Port meldet health UP | `healthAufDemManagementPort` | 200 mit `"status":"UP"` |
| Auf dem Management-Port echte Messwerte | `prometheusAufDemManagementPort` | enthält `jvm_memory_used_bytes`, `http_server_requests`, `application="api-gateway"` |
| Nicht freigegebene Endpunkte bleiben zu | `nurFreigegebeneEndpunkte` | `/actuator/env` und `/actuator/beans` liefern kein 200 |

Der vierte Test prüft bewusst den **Inhalt**, nicht nur den Statuscode: Eine
leere Antwort mit 200 wäre sonst grün.

Ein Detail, das beim Schreiben auffiel: `http_server_requests` entsteht erst
durch tatsächlichen Verkehr. Der Test schickt darum zuerst eine Anfrage an
den öffentlichen Port und holt erst danach die Messwerte. Ohne das hing das
Ergebnis von der Reihenfolge der Tests ab.

### Monitoring am laufenden System geprüft

Stack mit vierzehn Containern gestartet, danach geprüft:

| Was | Erwartung | Gemessen |
|---|---|---|
| Prometheus-Ziele | alle `up` | `api-gateway`, `eureka-server`, `product-service`, `cart-service`, `prometheus` — alle `up` |
| Grafana-Datenquelle | automatisch eingerichtet | `Prometheus → http://prometheus:9090`, als Standard |
| Dashboard | automatisch geladen | «Shop», uid `shop-uebersicht` |
| Abfrage `up` über Grafana | liefert Werte | 5 Messreihen, alle `=1` |
| Abfrage `rate(http_server_requests_seconds_count[1m])` | liefert Werte | 4 Messreihen |
| Abfrage `jvm_memory_used_bytes{area="heap"}` | liefert Werte | 4 Messreihen |
| Abfrage `resilience4j_circuitbreaker_state` | liefert Werte | 6 Messreihen, `product-service-cb closed = 1` |
| `GET :8080/actuator/prometheus` von aussen | **nicht** erreichbar | 401 |
| `GET :8090/actuator/prometheus` von aussen | **nicht** erreichbar | keine Verbindung |

Die letzten beiden Zeilen sind der eigentliche Punkt: Die Messwerte sind nur
aus dem internen Docker-Netz zu holen.

## End-to-End-Test

`BestelldurchlaufE2ETest` prüft den Durchlauf an der **laufenden** Anwendung:
echte Services, echte Datenbanken, echtes Kafka. Alle Aufrufe gehen über das
Gateway auf Port 8080, nie direkt an einen Service — genau so ruft auch das
Frontend die Anwendung auf.

### Die sieben Tests

| Test | Was geprüft wird |
|---|---|
| `bestellungReserviertBestandImLager` | der ganze Durchlauf in sechs Schritten, siehe unten |
| `ohneTokenKeinZugriff` | Warenkorb und Bestellungen 401, Katalog 200 |
| `fremderWarenkorbIstVerboten` | Annas Token auf Brunos Warenkorb: 403 |
| `gefaelschteIdentitaetWirdVerworfen` | Anna bestellt mit `X-User-Id: bruno` — die Bestellung gehört anna |
| `leererWarenkorbErzeugtKeineBestellung` | 400 |
| `bestandAendernNurAlsAdmin` | 403 als Kundin, 200 als Admin |
| `zuGrosseMengeWirdAbgelehnt` | Bestellung entsteht, Reservierung `ABGELEHNT`, Bestand unverändert |

### Der Hauptdurchlauf

1. Anmelden als `anna`, Token holen
2. Kabel mit Menge 2 in den Warenkorb
3. Bestellen — Status `NEU`, Besitzerin `anna`
4. Bestellung über `GET /orders/{id}` wieder lesen
5. Warenkorb ist danach leer
6. Reservierung prüfen und dass der verfügbare Bestand um genau 2 gesunken ist

Schritt 6 läuft über Kafka und kommt verzögert an. Gewartet wird mit
`await().atMost(Duration.ofSeconds(30))`, nicht mit `Thread.sleep`.

### Zwei Dinge, die der Test beim Schreiben gelernt hat

**Die Bereitschaftsprüfung muss jeden Service abdecken.** Im ersten Entwurf
wartete sie nur auf `/products`. Vier von sieben Tests scheiterten daraufhin
am `cart-service`, der noch nicht bereit war — mit 500 und
`Unable to find instance for cart-service`. Nach `docker compose up` dauert
es rund eine Minute, bis das Gateway alle Services kennt. Jetzt wartet der
Test auf `/products`, `/carts`, `/orders` und `/inventory`.

**Ein End-to-End-Test läuft nicht auf der grünen Wiese.** Der Test
`zuGrosseMengeWirdAbgelehnt` erwartete zuerst `reserved == 0`. Das stimmte
nur beim allerersten Lauf: Reservierungen aus früheren Durchläufen bleiben
im Lager stehen, und `PUT /inventory/{id}` setzt nur den verfügbaren
Bestand. Jetzt misst der Test den Vorzustand und prüft, dass er sich nicht
verändert hat.

Zur Kontrolle zweimal hintereinander auf demselben Stack ausgeführt: beide
Male 7 Tests grün.

### Gegenprobe am End-to-End-Test

**Eingebauter Fehler:** In `OrderService.create()` wurde `warenkorb.clear(userId)`
entfernt — der Warenkorb bleibt nach der Bestellung gefüllt.

Dann neu gebaut, der `order-service`-Container ausgetauscht und der Test
gegen die laufende Anwendung gestartet.

**Ergebnis: BUILD FAILURE**, 2 von 7 Tests rot:

```
BestelldurchlaufE2ETest.bestellungReserviertBestandImLager
  (Schritt 5: Warenkorb ist danach leer)
BestelldurchlaufE2ETest.zuGrosseMengeWirdAbgelehnt
```

Das ist der Beleg, dass der Test wirklich die ganze Kette prüft und nicht
nur ein paar Statuscodes. Fehler zurückgenommen, danach wieder 7 grün.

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

### Zwei weitere Gegenproben im `inventory-service`

**Fehler 1 — ein Stück zu viel.** In `Stock.reserviere()` wurde die Prüfung
`menge > available` auf `menge > available + 1` verschoben. Damit liesse
sich genau ein Stück mehr reservieren, als im Lager liegt.

**Ergebnis:** 2 Tests rot.

```
StockTest.lehntZuGrosseMengeAb
StockTest.lehntReservierungAusLeeremLagerAb
```

Das ist der gefährlichere Fehlertyp: Er ist nur um eins daneben und wäre im
Betrieb erst aufgefallen, wenn ein Produkt fast ausverkauft ist.

**Fehler 2 — Idempotenzprüfung ausgehebelt.** In
`ReservationService.reserviereFuerBestellung()` wurde
`if (reservationRepository.existsByOrderId(...))` durch `if (false)` ersetzt.
Damit würde dieselbe Kafka-Nachricht bei einer erneuten Zustellung ein
zweites Mal verarbeitet.

**Ergebnis:** 7 von 31 Tests schlugen an, davon zwei als echter fachlicher
Nachweis:

```
ReservationServiceTest.verarbeitetDieselbeNachrichtNurEinmal
OrderEventListenerIntegrationTest.verarbeitetDieselbeNachrichtNurEinmal
  » ConditionTimeout
```

Die übrigen fünf sind `UnnecessaryStubbing`-Fehler: Der Mock für
`existsByOrderId` wird durch den eingebauten Fehler nie mehr aufgerufen. Das
ist ein Nebeneffekt von Mockitos strikter Prüfung, kein zusätzlicher
inhaltlicher Beweis — ehrlicherweise gesagt.

Entscheidend ist, dass der Fehler auf **zwei Ebenen** auffällt: im Unit-Test
mit Mocks und im Integrationstest mit echtem Kafka.

Beide Fehler wurden vollständig entfernt, danach wieder 31 Tests grün.

### Zwei Gegenproben in Woche 15: die Authentisierung

**Fehler 1 — die Umhüllung weggelassen.** In `JwtAuthenticationFilter` wurde
`new TrustedUserHeadersRequest(anfrage, token)` durch die rohe Anfrage
ersetzt. Damit käme eine selbst gesetzte `X-User-Id` beim Service an.

**Ergebnis: BUILD FAILURE**, 2 Tests rot — genau die beiden, die zählen:

```
ProtectedRoutesIntegrationTest.gibtBenutzerAnDenServiceWeiter
ProtectedRoutesIntegrationTest.verwirftGefaelschteBenutzerId
```

**Fehler 2 — die Besitzregel ausgehebelt.** In
`CartOwnerAuthorizationManager` wurde die Entscheidung auf `true`
festgenagelt. Damit dürfte jeder jeden Warenkorb öffnen.

**Ergebnis: BUILD FAILURE**, 4 Tests rot:

```
ProtectedRoutesIntegrationTest.fremderWarenkorbIstVerboten
ProtectedRoutesIntegrationTest.fremderWarenkorbAuchInUnterpfaden
ProtectedRoutesIntegrationTest.warenkorbBrauchtToken
ProtectedRoutesIntegrationTest.warenkorbMitUngueltigemTokenAbgewiesen
```

Bemerkenswert: Diese eine Regel hält gleich vier Fälle auseinander — kein
Token, ungültiges Token, fremder Warenkorb, fremder Unterpfad. Fällt sie
weg, fällt alles vier weg.

### Eine Gegenprobe, die nichts gefunden hat — und warum das lehrreich war

Der erste Versuch zu Fehler 1 war ein anderer: In
`TrustedUserHeadersRequest` wurde nur `getHeader(...)` ausgehebelt, sodass
es die ursprüngliche Kopfzeile zurückgab.

**Ergebnis: BUILD SUCCESS.** Kein einziger Test wurde rot.

Zuerst sah das nach einer Lücke in den Tests aus. Tatsächlich war es eine
Erkenntnis über den Code: Spring Cloud Gateway kopiert die Kopfzeilen beim
Weiterleiten über `getHeaderNames()` und `getHeaders(name)`, nicht über
`getHeader(name)`. Das Verhalten hat sich durch den eingebauten Fehler also
gar nicht geändert — es gab nichts zu finden.

Wir haben die Methode trotzdem behalten: Wer die Anfrage direkt ausliest,
soll denselben Wert sehen wie der weitergeleitete Aufruf. Aber wir wissen
jetzt, welche der drei Methoden die sicherheitsrelevante ist.

Beide echten Fehler wurden vollständig entfernt, danach wieder 45 Tests im
Gateway grün.

### Zwei Gegenproben in den Services

**Fehler 1 — Rollen als Teilzeichenkette gesucht.** In
`Rollen.enthaeltAdmin()` wurde `aus(kopfzeile).contains(ADMIN)` durch
`kopfzeile.contains(ADMIN)` ersetzt. Damit gälte auch `ADMINISTRATOR` als
`ADMIN`.

**Ergebnis: BUILD FAILURE**, 2 Tests rot:

```
RollenTest.verwechseltKeineAehnlichenRollen
InventoryControllerIntegrationTest.aehnlicheRolleGenuegtNicht
  Status expected:<403> but was:<200>
```

Ein lehrreicher Fehler: Er sieht beim Lesen völlig harmlos aus und fällt
nur auf, wenn man gezielt eine ähnlich aussehende Rolle ausprobiert.

**Fehler 2 — Identitätsprüfung ausgehebelt.** In
`OrderService.pruefeIdentitaet()` wurde die Prüfung entfernt, sodass eine
leere `X-User-Id` durchgereicht wird.

**Ergebnis: BUILD FAILURE**, 2 Tests rot — und zwar mit 503 statt 400:

```
OrderControllerIntegrationTest.leereKopfzeileLegtNichtsAn
OrderControllerIntegrationTest.nurLeerzeichenZaehltNicht
  Status expected:<400> but was:<503>
```

Der Statuscode verrät die Folge: Ohne Prüfung geht der Aufruf mit leerem
Namen an den `cart-service`, läuft dort ins Leere und öffnet nach zwei
Versuchen den Circuit Breaker. Ein Fehler im eigenen Aufruf zieht dann den
Partner-Service in Mitleidenschaft.

Beide Fehler wurden vollständig entfernt, danach wieder 54 beziehungsweise
43 Tests grün.

### Gegenprobe in Woche 16: der getrennte Management-Port

**Eingebauter Fehler:** In der Konfiguration des Gateways wurde
`management.server.port: 8090` entfernt. Damit laufen die Actuator-Endpunkte
wieder auf dem öffentlichen Port 8080.

**Ergebnis: BUILD FAILURE**, 2 Tests rot:

```
ActuatorIntegrationTest.getrennteports
ActuatorIntegrationTest.keineMesswerteAufDemOeffentlichenPort
```

Der Fehler ist eine einzige gelöschte Zeile in einer YAML-Datei und hätte
ohne diesen Test niemand bemerkt — die Anwendung läuft ja weiter, und die
Messwerte kommen auch an. Nur eben für alle sichtbar.

Zurückgenommen, danach wieder 50 Tests im Gateway grün.

### Prüfung des Monitorings mit Wellingtons Services

Nach dem Nachtragen der beiden Prometheus-Ziele am laufenden System geprüft:

| Ziel | Zustand |
|---|---|
| `api-gateway`, `eureka-server`, `product-service`, `cart-service` | `up` |
| **`order-service`, `inventory-service`** | **`up`** |
| `prometheus` | `up` |

Dazu der Circuit Breaker im Bild: `docker compose stop product-service`,
danach sechs Versuche, etwas in den Warenkorb zu legen — alle 503. Direkt
aus den Messwerten des `cart-service` gelesen:

```
resilience4j_circuitbreaker_state{application="cart-service",
  name="product-service-cb",state="open"} 1.0
```

Genau das zeigt das Dashboard-Panel «Zustand des Circuit Breakers». Ein
Hinweis für die Vorführung: Die Wartezeit beträgt nur 10 Sekunden, danach
schliesst sich der Kreis von selbst wieder. Wer zu lange wartet, sieht
nichts mehr.

## Abdeckungsbericht mit JaCoCo

Der Bericht entsteht bei jedem `./mvnw verify` und liegt pro Service unter
`<service>/target/site/jacoco/index.html`.

```bash
./mvnw clean verify && open cart-service/target/site/jacoco/index.html
```

Stand 01.01.2027, Abdeckung der Instruktionen:

| Service | Abdeckung | Abgedeckt / Total |
|---|---|---|
| `cart-service` | 99 % | 511 / 516 |
| `api-gateway` | 97 % | 794 / 817 |
| `order-service` | 95 % | 664 / 696 |
| `inventory-service` | 92 % | 714 / 773 |
| `product-service` | 82 % | 344 / 416 |
| `eureka-server` | 37 % | 3 / 8 |

Zur Einordnung: Das `api-gateway` ist mit der Authentisierung von 25 auf 799
Instruktionen gewachsen und liegt nun bei 97 Prozent — Sicherheitscode wollen
wir vollständig geprüft haben. Beim `eureka-server` gibt es praktisch keinen
eigenen Code, die Arbeit machen Annotationen und Konfiguration. Beim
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
| `Order` und `OrderStatus` | Test zuerst geschrieben, roter Lauf belegt (28 Tests: 1 Failure, 25 Errors), danach umgesetzt |
| `Stock` und `ReservationService` | Test zuerst geschrieben, rote Läufe belegt (12 bzw. 8 Tests), danach umgesetzt. Zwei Gegenproben mit absichtlichen Fehlern |
| Kafka-Strecke `order-service` → `inventory-service` | Integrationstest mit EmbeddedKafka auf beiden Seiten, dazu der Durchstich im laufenden System |
| Frontend | Im laufenden Stack geöffnet und der Bestelldurchlauf von Hand ausgeführt |
| `JwtService` | Test zuerst geschrieben, roter Lauf belegt (11 Tests: 11 Errors), danach umgesetzt. Die Clock kommt von aussen, damit sich ein abgelaufenes Token prüfen lässt |
| Security-Konfiguration und Filter | 34 Integrationstests zu den geschützten Endpunkten, dazu zwei Gegenproben mit absichtlichen Fehlern und eine Prüfung am laufenden System |
| Monitoring mit Actuator, Prometheus und Grafana | 5 Integrationstests zur Trennung der Ports, dazu eine Gegenprobe und eine Prüfung am laufenden System: alle Prometheus-Ziele oben, alle sechs Dashboard-Abfragen liefern Werte |
| End-to-End-Test | 7 Tests gegen die laufende Anwendung, zweimal hintereinander ausgeführt. Gegenprobe: Warenkorb nach der Bestellung nicht geleert — 2 Tests rot |
| Docker Compose und Dockerfiles | Stack gestartet, alle zwölf Container oben, Durchstich über das Gateway von Hand geprüft |

Zwei Dinge sind dabei zuerst schiefgegangen, beide erst beim Starten sichtbar:

1. In `docker-compose.yml` stand bei Kafka `KAFKA_LISTENERS:
   PLAINTEXT://0.0.0.0:9092`. Kafka lehnt `0.0.0.0` als angekündigte Adresse
   ab und startet gar nicht. Richtig ist `PLAINTEXT://:9092` ohne Hostnamen.
2. Ein altes Docker-Volume aus einem früheren Lauf enthielt noch eine
   PostgreSQL mit anderem Passwort. PostgreSQL übernimmt `POSTGRES_PASSWORD`
   nur beim allerersten Start auf leerem Verzeichnis. Behoben mit
   `docker compose down -v`.

Beides hätte kein Unit-Test gefunden — dafür braucht es den echten Start.

## Geänderte Tests und Begründung

| Test | Änderung | Begründung |
|---|---|---|
| `RoutingIntegrationTest` (Woche 15) | Meldet sich jetzt an, bevor es `/carts`, `/orders` und `/inventory` aufruft | Diese Pfade sind seit Woche 15 geschützt. Das **Routing** hat sich nicht geändert — nur wer durchkommt. Ohne Anmeldung würde der Test die Zugriffsregeln prüfen statt das Routing, und dafür gibt es `ProtectedRoutesIntegrationTest`. Die Assertions zum Routing selbst sind unverändert. |
| `RoutingIntegrationTest.unbekannterPfadLiefert404` → `unbekannterPfad` | Prüft jetzt beide Fälle: angemeldet 404, ohne Anmeldung 401 | Ein unbekannter Pfad fällt seit Woche 15 unter `anyRequest().authenticated()` und liefert ohne Token 401. Der Test ist dadurch **strenger**, nicht schwächer: Er prüft nun zwei Verhalten statt einem. Dass von aussen nicht erkennbar ist, welche Pfade existieren, ist gewollt. |
| `ProtectedRoutesIntegrationTest.ohneAnmeldungKeineBenutzerId` | Erwartete zuerst, dass die gefälschte Kopfzeile durchkommt; erwartet jetzt, dass sie entfernt wird | Der erste Entwurf hat das tatsächliche Verhalten festgeschrieben statt das gewünschte. Danach wurde der **Code** geändert, sodass die Kopfzeilen auch ohne Token entfernt werden, und der Test entsprechend verschärft. |

Kein Test wurde abgeschwächt, um grün zu werden.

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

Der End-to-End-Test braucht die laufende Anwendung und wird deshalb beim
normalen Lauf übersprungen. Gestartet wird er ausdrücklich:

```bash
cp .env.example .env
./mvnw clean package -DskipTests
docker compose up -d --build
./mvnw -pl e2e-tests test -DskipE2E=false
```

Nach `docker compose up` dauert es rund eine Minute, bis das Gateway alle
Services kennt. Der Test wartet selbst darauf, man muss also nicht von Hand
zählen.

## Offene Punkte
- Ein eigener Test für den Fallback des Circuit Breakers im `order-service`
  (`CartGateway`). Das Muster ist dasselbe wie in
  `ProductCatalogCircuitBreakerTest`; der Fall ist bisher nur über Mocks in
  `OrderServiceTest` abgedeckt
- `Stock.gibFrei` wird von keinem Ablauf aufgerufen: Eine stornierte
  Bestellung gibt den reservierten Bestand noch nicht frei
- Das Frontend hat keine automatischen Tests. Die Anmeldung wurde von Hand
  über Port 3000 geprüft. Ein Playwright-Test wäre der nächste Schritt —
  gerade weil dort schon ein Fehler gesteckt hat, den erst das Ausprobieren
  im Browser gezeigt hat (`/auth` fehlte im nginx-Proxy)
