# Teststrategie und Testfälle

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington Dias Santos.

Stand: Woche 13, 10.12.2026.

## Grundsatz

Eine KI schreibt schnell Code, der plausibel aussieht. Ob er stimmt, sieht man
ihm nicht an. Prüfen kann das nur ein Test, der rot wird, wenn das Verhalten
falsch ist. Darum gilt bei uns: **Code ohne Test gilt als ungeprüft.**

Für Fachlogik schreiben wir zuerst den Test, lassen ihn rot laufen und bauen
danach die Umsetzung. Den roten Lauf halten wir fest — ohne ihn wissen wir
nicht, ob der Test überhaupt etwas prüft.

## Geplante Testebenen

| Ebene | Was geprüft wird | Werkzeuge | Umfang |
|---|---|---|---|
| Unit | Fachlogik einzeln, ohne Infrastruktur: Warenkorbsumme, Lagerbestand, Statuswechsel einer Bestellung | JUnit 5, AssertJ, Mockito | in jedem Service |
| Integration | Controller, Service, Repository und eine echte Datenbank zusammen | `@SpringBootTest`, MockMvc, Testcontainers | mindestens einer pro Service |
| Fehlerfall | Der Fallback greift, wenn der Partner-Service ausfällt oder zu langsam ist | WireMock | einer pro Circuit Breaker |
| End-to-End | Der ganze Bestelldurchlauf über das Gateway | REST Assured, Awaitility | einer für den Durchlauf unten |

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

Sobald es ab Woche 14 Services gibt, startet ein Befehl alle Tests:

```bash
./mvnw clean verify
```

Der End-to-End-Test braucht die laufende Anwendung und bekommt einen eigenen
Befehl. Beides kommt in die `README.md`, sobald es so weit ist.

## Offene Punkte

- Teststrategie umsetzen, sobald die Services ab Woche 14 stehen
- Abdeckungsbericht mit JaCoCo pro Service einrichten
- Ergebnisse der Testläufe hier festhalten
- Gegenprobe mit absichtlichem Fehler durchführen und dokumentieren
