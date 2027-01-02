# Architektur

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington Dias Santos.

Stand: Woche 16, 01.01.2027.

## Projektdefinition

Wir bauen einen kleinen Online-Shop als Microservices. Eine Kundin meldet sich
am Gateway an, stöbert im Katalog, legt Produkte in den Warenkorb und
bestellt. Die Bestellung löst im Hintergrund eine Reservierung im Lager aus.

Der Shop muss nicht fertig sein. Er soll zeigen, wie die Teile
zusammenspielen: ein Einstiegspunkt nach aussen, mehrere Services mit je
eigener Datenbank, ein synchroner Aufruf zwischen zwei Services und ein
asynchroner über Kafka.

Wir haben den Zuschnitt so gewählt, dass jede Person ein in sich
geschlossenes Stück besitzt und wir uns nicht gegenseitig blockieren. Wer
welchen Teil übernimmt, steht in [arbeitsweise.md](arbeitsweise.md).

## Services und ihre Aufgaben

| Service | Port | Aufgabe | Wichtigste Endpunkte |
|---|---|---|---|
| `eureka-server` | 8761 | Service Discovery: Jeder Service meldet sich hier an, das Gateway findet ihn darüber | — |
| `api-gateway` | 8080 | Einziger Einstieg von aussen, Routing, später die Anmeldung | `POST /auth/login` |
| `product-service` | 8081 | Produktkatalog: Namen, Beschreibungen, Preise | `GET /products`, `GET /products/{id}`, `POST`, `PUT`, `DELETE` |
| `cart-service` | 8082 | Warenkorb: Produkte hinzufügen und entfernen | `GET /carts/{userId}`, `POST /carts/{userId}/items`, `DELETE /carts/{userId}/items/{productId}` |
| `order-service` | 8083 | Bestellungen anlegen, lesen, Status ändern | `POST /orders`, `GET /orders/{id}`, `PUT /orders/{id}/status` |
| `inventory-service` | 8084 | Lagerbestand und Reservierungen | `GET /inventory/{productId}`, `PUT /inventory/{productId}` |
| `frontend` | 3000 | Oberfläche für den ganzen Durchlauf | — |

Das ergibt den Warenkorb-Service plus drei weitere fachliche Services, dazu
Gateway, Eureka und das Frontend.

## Architekturskizze

```mermaid
flowchart TB
    Browser["Frontend<br/>React, Port 3000"]
    GW["api-gateway<br/>Port 8080"]
    EUR["eureka-server<br/>Port 8761"]

    PS["product-service<br/>Port 8081"]
    CS["cart-service<br/>Port 8082"]
    OS["order-service<br/>Port 8083"]
    IS["inventory-service<br/>Port 8084"]

    PDB[("product-db<br/>PostgreSQL")]
    CDB[("cart-db<br/>MongoDB")]
    ODB[("order-db<br/>PostgreSQL")]
    IDB[("inventory-db<br/>PostgreSQL")]

    TOPIC{{"Kafka-Topic<br/>orders.created"}}

    Browser -->|REST| GW
    GW -->|/products/**| PS
    GW -->|/carts/**| CS
    GW -->|/orders/**| OS
    GW -->|/inventory/**| IS

    CS -->|"Feign + Circuit Breaker"| PS
    OS -->|"Feign + Circuit Breaker"| CS

    OS -->|sendet| TOPIC
    TOPIC -->|hört zu| IS

    PS --- PDB
    CS --- CDB
    OS --- ODB
    IS --- IDB

    GW -.meldet sich an.-> EUR
    PS -.meldet sich an.-> EUR
    CS -.meldet sich an.-> EUR
    OS -.meldet sich an.-> EUR
    IS -.meldet sich an.-> EUR
```

Von aussen erreichbar sind nur das Frontend und das Gateway. Die Services und
sämtliche Datenbanken bleiben im internen Docker-Netz.

## Bestelldurchlauf

In wenigen Sätzen: Die Kundin meldet sich an und bekommt ein Token. Sie legt
ein Produkt in den Warenkorb; der `cart-service` holt dafür Name und Preis
beim `product-service`. Beim Bestellen liest der `order-service` den
Warenkorb, speichert die Bestellung und meldet sie über Kafka. Der
`inventory-service` hört auf diese Meldung und reserviert den Bestand. Danach
ist der Warenkorb leer.

```mermaid
sequenceDiagram
    participant F as Frontend
    participant G as api-gateway
    participant C as cart-service
    participant P as product-service
    participant O as order-service
    participant K as Kafka orders.created
    participant I as inventory-service

    F->>G: POST /auth/login
    G-->>F: Token

    F->>G: POST /carts/anna/items
    G->>C: weiterleiten
    C->>P: GET /products/1 (Feign)
    P-->>C: Name und Preis
    C-->>F: Warenkorb mit Summe

    F->>G: POST /orders
    G->>O: weiterleiten
    O->>C: GET /carts/anna (Feign)
    C-->>O: Positionen
    O->>O: Bestellung speichern
    O->>K: Ereignis senden
    O->>C: Warenkorb leeren
    O-->>F: Bestellung mit Status NEU

    K-->>I: Ereignis zustellen
    I->>I: Bestand reservieren
```

Den Durchlauf als Testfall, also mit konkreten Eingaben und dem erwarteten
Ergebnis in jedem Service, beschreibt [testing.md](testing.md). Daraus
entsteht später der End-to-End-Test.

## Begründung der Datenbankwahl

Jeder Service hat seine eigene Datenbank. Eine gemeinsame Datenbank würde die
Services über das Schema koppeln: Niemand könnte mehr eine Tabelle ändern,
ohne alle anderen zu fragen. Genau das wollen wir mit Microservices vermeiden.

| Service | Datenbank | Warum |
|---|---|---|
| `product-service` | PostgreSQL | Produkte haben ein festes, flaches Schema und werden über mehrere Felder gesucht und sortiert. Vor allem aber sind Preise Geldbeträge: Dafür braucht es einen exakten Dezimaltyp (`numeric(10,2)`), kein Fliesskomma. Mit `double` ergibt 0.1 + 0.2 nicht 0.3, und bei Geld fällt das irgendwann auf. |
| `cart-service` | MongoDB | Ein Warenkorb ist genau ein Dokument pro Person: oben die Benutzer-Id, darin die Positionen. Es gibt keine Abfrage über Warenkörbe hinweg und keinen Join. Ein Lesezugriff holt immer den ganzen Warenkorb. Relational wären es zwei Tabellen und ein Join für etwas, das stets als Ganzes gelesen und geschrieben wird. Dazu kommt: Warenkörbe sind kurzlebig und werden nach der Bestellung geleert. |
| `order-service` | PostgreSQL | Eine Bestellung muss vollständig oder gar nicht entstehen, zusammen mit allen Positionen. Das ist genau der Fall für eine Transaktion. Dazu kommt der Statusverlauf, der später ausgewertet wird. |
| `inventory-service` | PostgreSQL | Reservierungen dürfen den Bestand nicht unter null bringen. Das ist ein Konsistenzproblem und gehört in eine relationale Datenbank mit Transaktionen. |

### Warum nicht überall dasselbe

Zwei Datenbanktypen bedeuten mehr Aufwand. Wir halten das trotzdem für
richtig, weil der Warenkorb wirklich anders aussieht als die übrigen Daten:
Er wird nur als Ganzes gelesen, nur von einer Person benutzt und nach der
Bestellung weggeworfen. Für genau diesen Zugriff ist ein Dokument die
einfachere Lösung.

Umgekehrt wäre MongoDB für Bestellungen und Lagerbestand die schlechtere
Wahl: Dort geht es um Beträge und Mengen, die zusammen stimmen müssen, und
dafür sind Transaktionen da.

### Wie die Datenbanken laufen

Alle Datenbanken starten als eigene Container über `docker compose`. Ihre
Ports sind nach aussen **nicht** veröffentlicht — erreichbar sind sie nur im
internen Docker-Netz.

Passwörter stehen nicht im Repository. `docker-compose.yml` liest sie aus der
Datei `.env`, die in `.gitignore` steht. Als Vorlage dient `.env.example` mit
Beispielwerten. Fehlt die Variable, bricht Compose mit einer klaren Meldung
ab, statt still ein Standardpasswort zu nehmen.

In den Tests laufen dieselben Datenbankversionen über Testcontainers, nicht
H2. H2 verhält sich bei Datentypen und Fehlermeldungen anders; ein Test gegen
H2 kann grün sein, während dieselbe Abfrage gegen die echte Datenbank bricht.

## Kommunikation zwischen den Services

| Weg | Wo | Warum dort |
|---|---|---|
| REST über Feign, synchron | `cart-service` → `product-service`, `order-service` → `cart-service` | Der Aufrufer braucht die Antwort sofort: ohne Preis kann der Warenkorb nicht rechnen |
| Kafka, asynchron | `order-service` → `inventory-service` | Die Kundin soll nicht warten, bis das Lager reserviert hat. Fällt das Lager kurz aus, bleibt die Meldung im Topic liegen |

Beide synchronen Aufrufe sichern wir mit einem Circuit Breaker und einem
Fallback ab, damit ein ausgefallener Service nicht den Aufrufer mitreisst.

## Authentisierung am Gateway

Die Anmeldung läuft vollständig am Gateway. Die Services dahinter prüfen
**kein** Token.

### Ablauf

1. `POST /auth/login` mit Benutzername und Passwort.
2. Spring Security prüft das Passwort gegen den hinterlegten BCrypt-Hash.
3. `JwtService` stellt ein mit HS256 signiertes Token aus. Darin stehen
   Benutzername (`sub`), Rollen (`roles`), Aussteller (`iss`) und Ablaufzeit
   (`exp`, eine Stunde).
4. Bei jedem weiteren Aufruf liest `JwtAuthenticationFilter` die Kopfzeile
   `Authorization: Bearer ...` und prüft Signatur, Aussteller und Ablauf.
5. `SecurityConfig` entscheidet anhand von Pfad, Methode und Rolle.
6. Die Anfrage wird mit `TrustedUserHeadersRequest` umhüllt und mit den
   Kopfzeilen `X-User-Id` und `X-User-Roles` weitergereicht.

```mermaid
sequenceDiagram
    participant F as Frontend
    participant G as api-gateway
    participant S as order-service

    F->>G: POST /auth/login (anna, Passwort)
    G->>G: BCrypt-Hash vergleichen
    G-->>F: Token (HS256, 1 h gültig)

    F->>G: POST /orders mit Bearer-Token
    G->>G: Signatur, Aussteller, Ablauf prüfen
    G->>G: X-User-Id auf "anna" setzen
    G->>S: POST /orders mit X-User-Id: anna
    S-->>F: Bestellung von anna
```

### Berechtigungen

| Pfad | Regel |
|---|---|
| `POST /auth/login` | offen |
| `GET /products`, `GET /products/{id}` | offen — im Katalog darf man ohne Anmeldung stöbern |
| `POST`, `PUT`, `DELETE` auf `/products/**` | Rolle `ADMIN` |
| `/carts/{userId}/**` | angemeldet **und** `{userId}` ist der eigene Name, oder Rolle `ADMIN` |
| `PUT /inventory/**` | Rolle `ADMIN` |
| alles Übrige, etwa `/orders/**` und `/auth/me` | angemeldet |

Die letzte Regel ist `anyRequest().authenticated()`, nicht `permitAll()`.
Was niemand ausdrücklich öffnet, bleibt geschlossen — ein vergessener neuer
Endpunkt ist dann zu streng, nicht zu offen.

### Warum eine eigene Regel für den Warenkorb

Eine Rollenprüfung genügt beim Warenkorb nicht: Anna und Bruno haben dieselbe
Rolle `CUSTOMER`. Entscheidend ist, ob der Name im Pfad zum Namen im Token
passt. Das macht `CartOwnerAuthorizationManager`. Ohne diese Regel könnte
jede angemeldete Person mit `GET /carts/bruno` einen fremden Warenkorb lesen.

### Sicherheitsüberlegungen

- **Keine Passwörter im Code.** In der Konfiguration stehen nur
  BCrypt-Hashes. Aus einem Hash lässt sich das Passwort nicht
  zurückrechnen. Der Signaturschlüssel kommt aus `JWT_SECRET`; ohne ihn
  erzeugt das Gateway beim Start einen zufälligen und schreibt eine Warnung.
  So gibt es keinen eingebauten Standardschlüssel — wichtig, weil dieses
  Repository öffentlich ist.
- **Gefälschte Kopfzeilen werden verworfen.** `TrustedUserHeadersRequest`
  bestimmt `X-User-Id` und `X-User-Roles` allein: Bei gültigem Token werden
  sie gesetzt, ohne Token entfernt. Was ein Client mitschickt, kommt nie beim
  Service an.
- **Die Services sind nicht von aussen erreichbar.** In `docker-compose.yml`
  veröffentlichen nur Gateway, Eureka und Frontend einen Port. Nur deshalb
  dürfen die Services der Kopfzeile überhaupt vertrauen.
- **Gleiche Fehlermeldung für falschen Benutzer und falsches Passwort.** So
  lässt sich nicht herausfinden, welche Benutzernamen existieren.
- **401 und 403 werden unterschieden.** 401 heisst «nicht angemeldet», 403
  heisst «angemeldet, aber nicht berechtigt».
- **Zustandslos, kein Cookie.** Deshalb ist CSRF-Schutz nicht nötig und
  abgeschaltet: Er schützt gegen Angriffe, die ein Cookie ausnutzen, und ohne
  Cookie gibt es nichts auszunutzen.
- **Tokens laufen ab.** Nach einer Stunde ist Schluss; ein gestohlenes Token
  ist nur begrenzt brauchbar.

**Was bewusst offen bleibt:** Innerhalb des Docker-Netzes ist der Verkehr
unverschlüsselt. In einem echten Shop kämen TLS zwischen den Services dazu
und ein Zahlungsdienstleister, der Kartendaten nie bis zu unseren Services
durchlässt. Für diese Schularbeit endet die Sicherheitsgrenze am Gateway.

## Monitoring

Drei Fragen soll das Monitoring beantworten: Läuft alles? Wie schnell
antwortet es? Und wenn etwas kaputt ist — was genau?

### Wie die Messwerte entstehen

Jeder Service bringt **Actuator** mit und veröffentlicht drei Endpunkte:

| Endpunkt | Wofür |
|---|---|
| `/actuator/health` | Läuft der Dienst, und sind seine Datenbank und Kafka erreichbar? |
| `/actuator/info` | Name und Version |
| `/actuator/prometheus` | alle Messwerte im Format, das Prometheus versteht |

Mehr wird bewusst nicht freigegeben. `/actuator/env` und `/actuator/beans`
würden die ganze Konfiguration und alle Bohnen offenlegen.

**Prometheus** holt die Werte alle 15 Sekunden selbst ab (pull). Die Services
senden nichts von sich aus — dadurch steht die Liste der Ziele an einem Ort
und nicht in jedem Service eine Adresse.

**Grafana** liest aus Prometheus und zeigt das Dashboard. Datenquelle und
Dashboard sind als Dateien unter `monitoring/` abgelegt und werden beim Start
eingelesen. Nichts davon wird von Hand angeklickt, und nach einem frischen
Start ist alles sofort wieder da.

```mermaid
flowchart LR
    subgraph Services
        G["api-gateway<br/>Port 8090"]
        E["eureka-server"]
        P["product-service"]
        C["cart-service"]
        O["order-service"]
        I["inventory-service"]
    end

    PR["Prometheus<br/>Port 9090"]
    GR["Grafana<br/>Port 3001"]

    PR -->|holt /actuator/prometheus| G
    PR --> E
    PR --> P
    PR --> C
    PR --> O
    PR --> I
    GR -->|fragt ab| PR
```

### Warum das Gateway einen eigenen Management-Port hat

Das Gateway ist der **einzige** Dienst, der von aussen erreichbar ist. Liefen
seine Messwerte auf Port 8080, wären sie im Internet lesbar. Sie verraten
zwar keine Geschäftsdaten, aber durchaus, welche Pfade es gibt und wie oft
sie aufgerufen werden.

Deshalb läuft der Actuator des Gateways auf Port **8090**, und dieser Port
wird in `docker-compose.yml` nicht veröffentlicht. Prometheus erreicht ihn
aus dem internen Docker-Netz, von aussen kommt niemand hin.

Dafür gibt es in `SecurityConfig` eine zweite, vorgelagerte Filterkette nur
für die Actuator-Endpunkte. Ein blosses `permitAll` in der Hauptkette hätte
die Messwerte auch über 8080 freigegeben.

Die übrigen Services brauchen das nicht: Sie veröffentlichen ohnehin keinen
Port nach aussen.

### Was das Dashboard zeigt

| Panel | Frage |
|---|---|
| Erreichbare Services | Läuft jeder Dienst? |
| Anfragen pro Sekunde | Wie viel Verkehr, und wohin? |
| Antwortzeit, 95. Perzentil | Ist etwas langsam geworden? |
| Fehlerhafte Antworten | Häufen sich 4xx oder 5xx? |
| Belegter Heap-Speicher | Läuft ein Dienst voll? |
| Zustand des Circuit Breakers | Ist ein Partner-Service ausgefallen? |

Das letzte Panel ist das interessanteste: Springt der Kreis von `closed` auf
`open`, sieht man im selben Bild auch, welcher Service gerade keine Antwort
mehr gibt.

## Wichtige Entscheide

| Entscheid | Alternative | Warum so |
|---|---|---|
| Ein Topic `orders.created` statt mehrerer | je ein Topic pro Empfänger | Ein Ereignis beschreibt, was passiert ist. Wer darauf hört, ist Sache der Empfänger. Kommt später ein Versand-Service dazu, hört er einfach mit. |
| Nur das Gateway ist von aussen erreichbar | jeder Service mit eigenem Port nach aussen | Ein Ort für Routing und später für die Anmeldung. Die Services müssen sich nicht selbst schützen. |
| Zwei verschiedene Datenbanktypen | überall PostgreSQL | Der Warenkorb passt wirklich besser als Dokument. Wir wollen die Wahl begründen können und nicht nur eine Technologie kennen. |
| Eigene Datenbank pro Service | eine gemeinsame Datenbank | Eine gemeinsame Datenbank koppelt die Services über das Schema. Dann kann niemand mehr etwas ändern, ohne alle anderen zu fragen. |
| JWT, vom Gateway selbst ausgestellt | Keycloak oder ein anderer Identity Provider | Keycloak wäre realistischer, braucht aber einen weiteren Container und viel Konfiguration. Ein selbst ausgestelltes Token ist in wenigen Klassen vollständig nachvollziehbar und läuft ohne Internet — wichtig für das Code-Gespräch. |
| Prüfung nur am Gateway | jeder Service prüft selbst | Weniger doppelter Code und ein Ort, an dem die Regeln stehen. Bedingung dafür ist, dass die Services nicht von aussen erreichbar sind. |

## Offene Punkte

Diese Woche geht es nur um die Definition. Offen und für die nächsten Wochen
eingeplant:

- Woche 14: Services umsetzen, Datenbanken aufsetzen und die Wahl begründen, Swagger, erste Unit- und Integrationstests
- Woche 16: Monitoring mit Actuator, Prometheus und Grafana
- Woche 16: End-to-End-Test für den Bestelldurchlauf
- Woche 16: Startanleitung und Dokumentation final prüfen
