# Arbeitsweise

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington.

## Aufgabenverteilung

Wir haben das Projekt so geschnitten, dass jede Person ein in sich
geschlossenes Stueck besitzt und wir uns nicht gegenseitig blockieren. Jede
Person hat genau ein Integrationsmuster: Gabriele Feign mit Circuit Breaker,
Wellington Kafka.

| Gabriele | Wellington |
|---|---|
| Repo-Geruest, Parent-POM, Docker Compose | `order-service` mit Kafka-Producer |
| `eureka-server` | `inventory-service` mit Kafka-Consumer |
| `api-gateway` mit Routing | Frontend (React) |
| Authentisierung mit JWT und Spring Security | Modul `e2e-tests` (REST Assured, Awaitility) |
| `product-service` (PostgreSQL) | Unit- und Integrationstests seiner Services |
| `cart-service` (MongoDB, Feign, Circuit Breaker) | `docs/testing.md` fuer seine Teile |
| Tests fuer alles davon | |
| `docs/architektur.md`, `docs/arbeitsweise.md`, `README.md` | |

Die einzige Kopplung ist der Vertrag `GET /carts/{userId}`, den
`order-service` aufruft. Wellington kann ihn in seinen Tests mit WireMock
nachstellen und muss nicht warten.

Die offenen Aufgaben fuehren wir in `docs/aufgaben.md` als Liste mit
Zustaendigkeit. Wer eine Aufgabe anfaengt, hakt sie dort an; so sehen wir
beide, woran der andere gerade arbeitet, ohne nachfragen zu muessen.

## Git-Workflow

- **Eigene Identitaet.** Jede Person committet mit eigenem Namen und eigener
  E-Mail. Kein gemeinsames Konto, kein Sammel-Push von einem Geraet.
- **Feature-Branches.** Entwickelt wird auf `feature/<thema>`, zum Beispiel
  `feature/gateway-auth` oder `feature/order-service`. Direkt auf `main` wird
  nicht gepusht.
- **Pull Requests mit Review.** Jede Aenderung geht ueber einen Pull Request,
  den die andere Person anschaut, bevor gemerged wird.
- **Kein Squash ueber fremde Commits**, kein Force-Push auf `main`, keine
  rueckdatierten Commits.
- **Kleine Commits.** Lieber mehrere nachvollziehbare Schritte als ein grosser
  Commit kurz vor der Abgabe.

**Commit-Konvention:** Conventional Commits, Beschreibung auf Deutsch.

```
feat(gateway): Authentisierung mit JWT umsetzen
test(cart): Fallback des Circuit Breakers pruefen
docs(architektur): Datenbankwahl begruenden
fix(cart): items-Feld fuer Spring Data MongoDB beschreibbar machen
```

Aendert jemand einen bestehenden Test, steht die Begruendung in der
Commit-Nachricht und in `docs/testing.md`. Ohne Begruendung nehmen wir die
Aenderung zurueck.

Bei Pair-Programming benutzen wir den Trailer:

```
Co-authored-by: Vorname Nachname <mail@example.com>
```

### Zwischenfall am 10.12.2026: Repository neu angelegt

Beim Abgleich mit GitHub meldete `git fetch` *Repository not found*, und auch
`gh api repos/Gabrielelogiurato/m321-shop` antwortete mit 404. Das
Remote-Repository war nicht mehr vorhanden, obwohl zuvor zweimal erfolgreich
gepusht worden war.

Alle Commits lagen lokal vollstaendig vor. Das Repository wurde deshalb unter
demselben Namen neu angelegt und `main`, `feature/gateway-auth` sowie
`feature/shop-grundgeruest` erneut gepusht. Die Commit-Historie ist dadurch
unveraendert, die Commit-Hashes sind dieselben.

Wichtig fuer uns beide: Ein vorhandener Klon zeigt nach diesem Vorgang ins
Leere und muss neu geklont werden. Und: Ein Push ist kein Backup. Dass die
Arbeit nicht verloren ging, lag allein daran, dass beide lokalen Kopien noch
existierten.

## Einsatz von KI-Agenten

Wir arbeiten mit **Claude Code** als Agent im Repository. Der Agent schreibt
Code, wir entscheiden und pruefen.

**Wie wir den Agenten einsetzen**

1. **Zuerst die Analyse.** Vor jeder Aenderung liest der Agent den
   bestehenden Stand: welche Services es gibt, welche Konventionen gelten,
   was schon getestet ist. So entstehen keine Doppelspurigkeiten.
2. **Ein Thema pro Durchgang.** Wir geben dem Agenten eine abgegrenzte
   Aufgabe, zum Beispiel "Authentisierung am Gateway inklusive Tests", nicht
   "bau den Shop".
3. **Test zuerst bei Fachlogik.** Der Agent schreibt zuerst den Test, laesst
   ihn rot laufen und zeigt uns die Ausgabe. Erst danach entsteht die
   Umsetzung. Ohne den roten Lauf wissen wir nicht, ob der Test ueberhaupt
   etwas prueft.
4. **Entscheidungen bleiben bei uns.** Architektur, Branch-Namen,
   Klassennamen, Commits und Pushes bestaetigen wir ausdruecklich. Der Agent
   schlaegt vor und begruendet, wir entscheiden.
5. **Verstaendlichkeit vor Eleganz.** Wir muessen jeden Teil im Code-Gespraech
   ohne Internet und ohne KI erklaeren koennen. Code, den wir nicht erklaeren
   koennen, nehmen wir nicht. Das hat zum Beispiel gegen Keycloak und fuer ein
   selbst ausgestelltes JWT entschieden.

**Was der Agent nicht darf**

- Bestehende Tests abschwaechen, damit sie gruen werden
- Commits im Namen der jeweils anderen Person erzeugen
- Passwoerter oder Schluessel fest in den Code schreiben
- Aufgaben der anderen Person in den eigenen Branch implementieren

## Qualitaetssicherung

Bevor etwas auf `main` landet:

1. **Alle Tests gruen.** `./mvnw clean verify` laeuft durch.
2. **Assertions selbst gelesen.** Wir schauen jede Assertion an. Ein Test ohne
   sinnvolle Assertion oder einer, der nur Mocks prueft, zaehlt nicht.
3. **Gegenprobe.** Wir bauen absichtlich einen Fehler ein und pruefen, dass
   mindestens ein Test rot wird. Wird keiner rot, fehlt ein Test. Das Ergebnis
   der letzten Gegenprobe steht in `docs/testing.md`.
4. **Review durch die andere Person.** Der Pull Request wird angeschaut, bevor
   gemerged wird. Geprueft wird besonders: Verstehe ich diesen Code? Kann ich
   ihn im Code-Gespraech erklaeren?
5. **Dokumentation aktuell.** Aendert sich Architektur, Datenbankwahl oder
   Teststrategie, wird die passende Datei unter `docs/` im selben Pull Request
   nachgefuehrt.

## Was bisher gut und was weniger gut lief

- **Gut:** Der rote Testlauf vor der Umsetzung hat zweimal einen falsch
  gedachten Test aufgedeckt, bevor Code entstand.
- **Gut:** Integrationstests mit echter Datenbank haben einen Fehler gefunden
  (`final`-Feld in `Cart`), den kein Unit-Test mit Mocks gefunden haette.
- **Weniger gut:** Der Agent hat zuerst eine zweite `application.yml` im
  Testordner angelegt. Die hat die Hauptkonfiguration vollstaendig verdraengt,
  wodurch Tests aus dem falschen Grund fehlschlugen. Wir benutzen jetzt
  durchgaengig `application-test.yml` mit `@ActiveProfiles("test")`.
- **Weniger gut:** Nach dem Loeschen einer Konfigurationsdatei blieb eine
  veraltete Kopie unter `target/test-classes` liegen und verfaelschte die
  Fehlersuche. Bei unerklaerlichem Testverhalten zuerst `./mvnw clean`.
