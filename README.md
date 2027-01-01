# Shop als Microservices

Modul 321, Aufgabe 12: Praktische Umsetzungsarbeit Shop.

**Autoren:** Gabriele Logiurato, Wellington Dias Santos

Ein kleiner Online-Shop, aufgeteilt in mehrere Services. Eine Kundin stöbert
im Katalog, legt Produkte in den Warenkorb und bestellt. Die Bestellung löst
über Kafka eine Reservierung im Lager aus.

## Stand

Woche 15: Die Architektur steht, die Datenbanken laufen, Swagger ist da,
jeder Service hat Tests, und das Gateway prüft die Anmeldung.

| Woche | Was dazukommt | Stand |
|---|---|---|
| 13 | Projektdefinition, Architekturskizze, Bestelldurchlauf als Testfall | fertig |
| 14 | Services, Datenbanken, Swagger, erste Tests | fertig |
| 15 | Authentisierung am Gateway, geschützte Endpunkte | fertig |
| 16 | Monitoring, End-to-End-Test, alles grün | offen |

## Aufbau

| Modul | Port | Aufgabe | Datenbank |
|---|---|---|---|
| `eureka-server` | 8761 | Service Discovery | — |
| `api-gateway` | 8080 | Einstiegspunkt, Routing | — |
| `product-service` | 8081 | Produktkatalog | PostgreSQL |
| `cart-service` | 8082 | Warenkorb, Feign zum Katalog mit Circuit Breaker | MongoDB |
| `order-service` | 8083 | Bestellungen, Kafka-Producer | PostgreSQL |
| `inventory-service` | 8084 | Lagerbestand, Kafka-Consumer | PostgreSQL |
| `frontend` | 3000 | Oberfläche | — |

Die Begründung der Architektur und der Datenbankwahl steht in
[docs/architektur.md](docs/architektur.md).

## Voraussetzungen

- Java 17. Für Spring Boot 3.5 nötig; ein neueres JDK als Standard kann Probleme machen.
- Docker mit laufendem Daemon
- Kein Maven nötig, das Projekt bringt den Wrapper `./mvnw` mit

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

Wer **Colima** statt Docker Desktop benutzt, braucht für die Integrationstests
zusätzlich:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock" && export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

## Starten

Einmalig die Datei mit den Passwörtern anlegen:

```bash
cp .env.example .env
```

Danach die JARs bauen und den Stack starten:

```bash
./mvnw clean package -DskipTests
docker compose up --build
```

Die JARs werden zuerst lokal gebaut, die Dockerfiles kopieren sie nur noch
hinein. So braucht der Image-Bau kein Internet und ist auch offline schnell.

Wer Docker ohne das Compose-Plugin benutzt, schreibt statt `docker compose`
überall `docker-compose`. Die Befehle sind sonst identisch.

Nach rund einer Minute sind alle Services bei Eureka angemeldet.

| Adresse | Was |
|---|---|
| <http://localhost:8080> | API-Gateway, einziger Einstieg von aussen |
| <http://localhost:8761> | Eureka-Oberfläche: welche Services laufen |
| <http://localhost:8080/swagger-ui.html> | Swagger des Gateways |

Die Services und alle Datenbanken sind bewusst **nicht** nach aussen
veröffentlicht. Sie sind nur im internen Docker-Netz erreichbar.

## Anmelden

Seit Woche 15 braucht fast alles ein Token. Offen sind nur die Anmeldung
selbst und das Lesen des Katalogs.

```bash
curl -X POST http://localhost:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"anna","password":"anna123"}'
```

Das Token gehört in jede weitere Anfrage:

```bash
curl http://localhost:8080/carts/anna -H "Authorization: Bearer <token>"
```

**Demo-Zugangsdaten.** Sie gelten nur für die lokale Vorführung; in der
Konfiguration stehen ausschliesslich BCrypt-Hashes, nie die Passwörter.

| Benutzer | Passwort | Rollen |
|---|---|---|
| `anna` | `anna123` | `CUSTOMER` |
| `bruno` | `bruno123` | `CUSTOMER` |
| `admin` | `admin123` | `CUSTOMER`, `ADMIN` |

Wer was darf, steht in [docs/architektur.md](docs/architektur.md) unter
«Berechtigungen».

**Zum Signaturschlüssel:** `JWT_SECRET` in der `.env` ist Pflicht. Fehlt die
Variable, startet der Stack nicht — das ist Absicht, damit kein eingebautes
Geheimnis im Repository landet.

Stoppen:

```bash
docker compose down
```

Mit `docker compose down -v` werden zusätzlich die Datenbank-Volumes gelöscht.

## Tests

Alle Tests aller Services mit einem Befehl:

```bash
./mvnw clean verify
```

Nur ein Service:

```bash
./mvnw -pl cart-service verify
```

Docker muss laufen, weil die Integrationstests echte Datenbanken in
Containern starten.

Der Abdeckungsbericht entsteht bei jedem `verify` und liegt pro Service unter
`<service>/target/site/jacoco/index.html`.

Der End-to-End-Test gegen die laufende Anwendung kommt in Woche 16 dazu.

## Dokumentation

| Datei | Inhalt |
|---|---|
| [docs/architektur.md](docs/architektur.md) | Projektdefinition, Services, Architekturskizze, Begründung der Datenbankwahl |
| [docs/testing.md](docs/testing.md) | Teststrategie, Bestelldurchlauf als Testfall, Testergebnisse, Abdeckung |
| [docs/arbeitsweise.md](docs/arbeitsweise.md) | Aufgabenverteilung, Git-Workflow, Einsatz von KI-Agenten |
| [docs/aufgaben.md](docs/aufgaben.md) | Offene und erledigte Aufgaben mit Zuständigkeit |
