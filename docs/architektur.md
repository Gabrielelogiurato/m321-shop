# Architektur

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington.

## Projektdefinition

Ein kleiner Online-Shop fuer Schulmaterial und Zubehoer. Wir haben den Shop so
geschnitten, dass jeder Service genau eine fachliche Aufgabe hat und seine
eigenen Daten besitzt. Kein Service greift auf die Datenbank eines anderen zu.

Der Durchlauf, den die Anwendung zeigen soll: Eine Kundin meldet sich an,
sieht den Katalog, legt ein Produkt in den Warenkorb und bestellt. Die
Bestellung meldet dem Lager ueber Kafka, dass Ware zu reservieren ist.

## Services und ihre Aufgaben

| Service | Aufgabe | Wichtige Endpunkte |
|---|---|---|
| `eureka-server` | Service Discovery. Alle Services melden sich hier an. | Oberflaeche auf Port 8761 |
| `api-gateway` | Einziger Einstieg von aussen. Verteilt die Anfragen und prueft die Anmeldung. | `POST /auth/login`, `GET /auth/me` |
| `product-service` | Produktkatalog: Name, Beschreibung, Preis. | `GET /products`, `GET /products/{id}`, `POST /products`, `PUT /products/{id}`, `DELETE /products/{id}` |
| `cart-service` | Warenkorb pro Person: Positionen und Summe. | `GET /carts/{userId}`, `POST /carts/{userId}/items`, `DELETE /carts/{userId}/items/{productId}`, `DELETE /carts/{userId}` |
| `order-service` | Bestellungen anlegen und ihren Status fuehren. | `POST /orders`, `GET /orders/{id}`, `PUT /orders/{id}/status` |
| `inventory-service` | Lagerbestand und Reservierungen. | `GET /inventory/{productId}`, `GET /inventory/reservations/{orderId}` |

Der Lagerbestand steht bewusst **nicht** im Produktkatalog. Der Katalog
beschreibt, was es gibt und was es kostet; das Lager weiss, wie viel davon da
ist. Diese beiden Fragen aendern sich unterschiedlich oft und gehoeren deshalb
nicht in dieselbe Datenbank.

## Architekturskizze

```mermaid
flowchart TB
    FE["Frontend<br/>React"]
    GW["api-gateway :8080<br/>Routing + JWT"]
    EU["eureka-server :8761"]
    KAFKA["Kafka<br/>Topic orders.created"]

    PS["product-service :8081"]
    CS["cart-service :8082"]
    OS["order-service :8083"]
    IS["inventory-service :8084"]

    PDB[("PostgreSQL<br/>productdb")]
    CDB[("MongoDB<br/>cartdb")]
    ODB[("PostgreSQL<br/>orderdb")]
    IDB[("PostgreSQL<br/>inventorydb")]

    FE -->|HTTPS + Bearer-Token| GW
    GW --> PS
    GW --> CS
    GW --> OS
    GW --> IS

    GW -.Service finden.-> EU
    PS -.anmelden.-> EU
    CS -.anmelden.-> EU
    OS -.anmelden.-> EU
    IS -.anmelden.-> EU

    CS -->|"Feign + Circuit Breaker"| PS
    OS -->|Feign| CS
    OS -->|"Ereignis orders.created"| KAFKA
    KAFKA -->|"liest orders.created"| IS

    PS --- PDB
    CS --- CDB
    OS --- ODB
    IS --- IDB
```

## Bestelldurchlauf

```mermaid
sequenceDiagram
    participant F as Frontend
    participant G as api-gateway
    participant C as cart-service
    participant P as product-service
    participant O as order-service
    participant K as Kafka
    participant L as inventory-service

    F->>G: POST /auth/login (anna / anna123)
    G-->>F: JWT

    F->>G: POST /carts/anna/items {productId, quantity}
    G->>G: Token pruefen, X-User-Id setzen
    G->>C: POST /carts/anna/items
    C->>P: GET /products/{id} (Feign, Circuit Breaker)
    P-->>C: Name und Preis
    C-->>G: Warenkorb mit Summe

    F->>G: POST /orders
    G->>O: POST /orders
    O->>C: GET /carts/anna (Feign)
    C-->>O: Positionen
    O->>K: orders.created
    O-->>F: Bestellung mit Status NEU
    K-->>L: orders.created
    L->>L: Bestand reservieren
```

## Begruendung der Datenbankwahl

Anforderung 1 verlangt, dass wir begruenden, welcher Service welche Datenbank
nutzt. Jeder Service hat eine eigene Datenbank, damit ein Service sein Schema
aendern kann, ohne die anderen zu brechen.

| Service | Datenbank | Warum |
|---|---|---|
| `product-service` | PostgreSQL | Produkte haben ein festes, flaches Schema und werden ueber mehrere Felder gesucht und sortiert. Preise sind Geldbetraege, dafuer braucht es einen exakten Dezimaltyp (`numeric`), nicht Fliesskomma. Relational ist hier die naheliegende Wahl. |
| `cart-service` | MongoDB | Ein Warenkorb ist genau ein Dokument pro Person: oben die Benutzer-Id, darin die Positionen. Es gibt keine Abfrage ueber Warenkoerbe hinweg und keinen Join. Ein Lesezugriff holt den ganzen Warenkorb. Relational waeren es zwei Tabellen und ein Join fuer etwas, das immer als Ganzes gelesen und geschrieben wird. Ausserdem sind Warenkoerbe kurzlebig: nach der Bestellung werden sie geleert. |
| `order-service` | PostgreSQL | Eine Bestellung muss vollstaendig oder gar nicht entstehen, zusammen mit ihren Positionen. Dafuer braucht es eine Transaktion. Dazu kommt der Statusverlauf, der spaeter ausgewertet wird. |
| `inventory-service` | PostgreSQL | Reservierungen duerfen den Bestand nicht unter null bringen. Das ist ein Konsistenzproblem und gehoert in eine relationale Datenbank mit Transaktionen. |

Alle Datenbanken starten als eigene Container ueber `docker compose`
(Anforderung 2). Ihre Ports sind nach aussen **nicht** veroeffentlicht.

## Kommunikation zwischen den Services

| Weg | Wo | Warum dort |
|---|---|---|
| REST ueber Feign, synchron | `cart-service` → `product-service`, `order-service` → `cart-service` | Der Aufrufer braucht die Antwort sofort: ohne Preis kann der Warenkorb nicht rechnen. |
| Kafka, asynchron | `order-service` → `inventory-service` | Die Kundin soll nicht warten, bis das Lager reserviert hat. Faellt das Lager kurz aus, bleibt die Nachricht im Topic liegen und wird spaeter verarbeitet. |

## Circuit Breaker mit Fallback

Der Aufruf `cart-service` → `product-service` ist mit Resilience4j abgesichert.
Die Konfiguration steht in `cart-service/src/main/resources/application.yml`
unter der Instanz `product-service-cb`.

- Fenster: die letzten 4 Aufrufe, Schwelle 50 Prozent
- Oeffnet der Kreis, bleibt er 10 Sekunden offen und wechselt dann selbststaendig nach Half-Open
- **Fallback:** `ProductCatalogUnavailableException` → HTTP 503 mit klarer Meldung

Der Fallback liefert bewusst **keinen** Ersatzpreis. Ein erfundener Preis waere
fachlich falsch, der Warenkorb wuerde eine falsche Summe anzeigen. Stattdessen
bleibt der Warenkorb unveraendert und der Aufrufer erfaehrt, dass der Katalog
gerade nicht erreichbar ist.

Ein 404 vom Katalog ("dieses Produkt gibt es nicht") zaehlt **nicht** als
Ausfall. Das steht als `ignoreExceptions: feign.FeignException$NotFound` in der
Konfiguration. Ohne diese Zeile wuerden ein paar Tippfehler in Produkt-Ids den
Kreis oeffnen und den ganzen Katalog lahmlegen.

## Authentisierung am Gateway

Die Anmeldung laeuft vollstaendig am Gateway. Dahinter liegende Services
pruefen keine Tokens.

**Ablauf**

1. `POST /auth/login` mit Benutzername und Passwort.
2. Spring Security prueft das Passwort gegen den hinterlegten BCrypt-Hash
   (`UserConfig` → `InMemoryUserDetailsManager`, `AuthenticationManager`).
3. `JwtService` stellt ein mit HS256 signiertes Token aus. Darin stehen
   Benutzername (`sub`), Rollen (`roles`), Aussteller (`iss`) und Ablaufzeit
   (`exp`, standardmaessig eine Stunde).
4. Bei jedem weiteren Aufruf liest `JwtAuthenticationFilter` die Kopfzeile
   `Authorization: Bearer ...`, prueft Signatur, Aussteller und Ablauf und
   legt den Benutzer in den `SecurityContext`.
5. `SecurityConfig` entscheidet anhand von Pfad, Methode und Rolle.
6. Die Anfrage wird mit `TrustedUserHeadersRequest` umgehuellt und mit den
   Kopfzeilen `X-User-Id` und `X-User-Roles` an den Service weitergereicht.

**Berechtigungen**

| Pfad | Regel |
|---|---|
| `POST /auth/login` | offen |
| `GET /products`, `GET /products/{id}` | offen: im Katalog darf man ohne Anmeldung stoebern |
| `POST`, `PUT`, `DELETE` auf `/products/**` | Rolle `ADMIN` |
| `/carts/{userId}/**` | angemeldet **und** `{userId}` ist der eigene Benutzername, oder Rolle `ADMIN` |
| `PUT /inventory/**` | Rolle `ADMIN` |
| alles Uebrige, zum Beispiel `/orders/**` und `/auth/me` | angemeldet |

Die Regel fuer den Warenkorb steckt in `CartOwnerAuthorizationManager`. Ohne
sie koennte jede angemeldete Person mit `GET /carts/jemand-anders` fremde
Warenkoerbe lesen.

### Sicherheitsueberlegungen (Anforderung 4)

- **Keine Passwoerter im Code.** In der `application.yml` stehen nur
  BCrypt-Hashes. Der Signaturschluessel kommt aus der Umgebungsvariablen
  `JWT_SECRET`. Ist sie leer, erzeugt das Gateway beim Start einen zufaelligen
  Schluessel und schreibt eine Warnung. Dadurch gibt es keinen eingebauten
  Standardschluessel, den jemand aus dem Repository ablesen koennte.
- **Gefaelschte Kopfzeilen werden verworfen.** `TrustedUserHeadersRequest`
  ersetzt `X-User-Id` und `X-User-Roles` immer vollstaendig. Was ein Client
  selbst mitschickt, kommt nie beim Service an. Sonst koennte jemand einfach
  `X-User-Id: admin` senden.
- **Die Services sind nicht von aussen erreichbar.** In `docker-compose.yml`
  veroeffentlichen nur Gateway und Eureka einen Port. Nur deshalb duerfen die
  Services der Kopfzeile `X-User-Id` ueberhaupt vertrauen.
- **Gleiche Fehlermeldung fuer falschen Benutzer und falsches Passwort.** So
  laesst sich nicht herausfinden, welche Benutzernamen existieren.
- **Zustandslos, kein Cookie.** Deshalb ist CSRF-Schutz nicht noetig und
  abgeschaltet; der Schutz haengt allein am Token im `Authorization`-Header.
- **Tokens laufen ab.** Nach einer Stunde ist Schluss, ein gestohlenes Token
  ist nur begrenzt brauchbar.

**Was bewusst offen bleibt:** Innerhalb des Docker-Netzes ist der Verkehr
unverschluesselt und ungeprueft. In einem echten Shop kaemen TLS zwischen den
Services und ein Zahlungsdienstleister dazu, der Kartendaten nie bis zu unseren
Services durchlaesst. Fuer diese Schularbeit endet die Sicherheitsgrenze am
Gateway.

## Warum diese Entscheidungen

| Entscheidung | Alternative | Warum so |
|---|---|---|
| JWT, vom Gateway selbst ausgestellt | Keycloak oder ein anderer Identity Provider | Keycloak waere realistischer, braucht aber einen weiteren Container und viel Konfiguration. Ein selbst ausgestelltes Token ist in wenigen Klassen vollstaendig nachvollziehbar und laeuft ohne Internet. |
| Pruefung nur am Gateway | Jeder Service prueft selbst | Weniger doppelter Code und ein Ort, an dem die Regeln stehen. Bedingung dafuer ist, dass die Services nicht von aussen erreichbar sind. |
| Servlet-Gateway (`spring-cloud-starter-gateway-server-webmvc`) | Reaktives Gateway | Mit der Servlet-Variante funktioniert normales Spring Security mit `OncePerRequestFilter`. Das ist deutlich einfacher zu lesen als die reaktive Variante. |
| Preis wird im Warenkorb gespeichert | Preis bei jedem Lesen neu holen | Der Warenkorb bleibt lesbar, auch wenn der Katalog gerade ausfaellt, und der Preis zum Zeitpunkt des Hinzufuegens bleibt nachvollziehbar. |

## Offene Punkte

- `order-service`, `inventory-service`, Frontend und `e2e-tests` sind noch
  nicht umgesetzt (Zustaendigkeit Wellington). Gateway-Routen, Datenbanken und
  Kafka stehen dafuer bereits bereit.
- Monitoring mit Actuator, Prometheus und Grafana folgt in Woche 16.
