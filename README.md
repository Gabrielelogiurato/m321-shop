# Shop als Microservices

Modul 321, Aufgabe 12: Praktische Umsetzungsarbeit Shop.

**Autoren:** Gabriele Logiurato, Wellington

Ein kleiner Online-Shop, aufgeteilt in mehrere Services. Eine Kundin meldet
sich am Gateway an, stoebert im Katalog, legt Produkte in den Warenkorb und
bestellt. Die Bestellung loest ueber Kafka eine Reservierung im Lager aus.

## Aufbau

| Modul | Port | Aufgabe | Datenbank |
|---|---|---|---|
| `eureka-server` | 8761 | Service Discovery | — |
| `api-gateway` | 8080 | Einstiegspunkt, Routing, Anmeldung mit JWT | — |
| `product-service` | 8081 | Produktkatalog | PostgreSQL |
| `cart-service` | 8082 | Warenkorb, Feign zum Katalog mit Circuit Breaker | MongoDB |
| `order-service` | 8083 | Bestellungen, Kafka-Producer | PostgreSQL |
| `inventory-service` | 8084 | Lagerbestand, Kafka-Consumer | PostgreSQL |
| `frontend` | 3000 | Oberflaeche | — |

Die Begruendung der Architektur und der Datenbankwahl steht in
[docs/architektur.md](docs/architektur.md).

## Voraussetzungen

- Java 17 (fuer Spring Boot 3.5 noetig; ein neueres JDK als Standard kann Probleme machen)
- Docker mit laufendem Daemon
- Kein Maven noetig, das Projekt bringt den Wrapper `./mvnw` mit

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

## Starten

```bash
./mvnw clean package -DskipTests
docker compose up --build
```

Die JARs werden zuerst lokal gebaut, die Dockerfiles kopieren sie nur noch
hinein. So braucht der Image-Bau kein Internet und ist auch offline schnell.

Nach rund einer Minute sind alle Services bei Eureka angemeldet.

| Adresse | Was |
|---|---|
| <http://localhost:8080> | API-Gateway, einziger Einstieg von aussen |
| <http://localhost:8761> | Eureka-Oberflaeche: welche Services laufen |
| <http://localhost:8080/swagger-ui.html> | Swagger des Gateways |

Die Services und alle Datenbanken sind bewusst **nicht** nach aussen
veroeffentlicht. Sie sind nur im internen Docker-Netz erreichbar.

Stoppen:

```bash
docker compose down
```

Mit `docker compose down -v` werden zusaetzlich die Datenbank-Volumes geloescht.

## Anmelden und ausprobieren

Demo-Benutzer (die Passwoerter liegen nur als BCrypt-Hash in der Konfiguration):

| Benutzer | Passwort | Rollen |
|---|---|---|
| `anna` | `anna123` | CUSTOMER |
| `bruno` | `bruno123` | CUSTOMER |
| `admin` | `admin123` | CUSTOMER, ADMIN |

```bash
# 1. Anmelden und Token merken
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"anna","password":"anna123"}' | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
```

```bash
# 2. Katalog ansehen (geht auch ohne Token)
curl -s http://localhost:8080/products
```

```bash
# 3. Produkt in den Warenkorb legen (braucht ein Token)
curl -s -X POST http://localhost:8080/carts/anna/items \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2}'
```

```bash
# 4. Ohne Token wird derselbe Aufruf mit 401 abgewiesen
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/carts/anna
```

```bash
# 5. Mit Annas Token ist Brunos Warenkorb mit 403 gesperrt
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/carts/bruno \
  -H "Authorization: Bearer $TOKEN"
```

## Tests

Alle Tests aller Services mit einem Befehl:

```bash
./mvnw clean verify
```

Die Integrationstests starten PostgreSQL und MongoDB ueber Testcontainers,
dafuer muss Docker laufen. Wer **Colima** statt Docker Desktop benutzt,
braucht vorher zusaetzlich:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock" && export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

Nur ein einzelner Service:

```bash
./mvnw -f cart-service/pom.xml verify
```

Der Abdeckungsbericht liegt danach pro Service unter
`<service>/target/site/jacoco/index.html`.

Teststrategie, Bestelldurchlauf als Testfall und die mit KI entstandenen Teile
stehen in [docs/testing.md](docs/testing.md).

### End-to-End-Test

> Noch offen. Das Modul `e2e-tests` kommt zusammen mit `order-service` und
> `inventory-service` dazu. Geplanter Befehl bei laufender Anwendung:
>
> ```bash
> ./mvnw -f e2e-tests/pom.xml verify
> ```

## Konfiguration

| Umgebungsvariable | Wofuer | Vorgabe |
|---|---|---|
| `JWT_SECRET` | Schluessel zum Signieren der Tokens, mindestens 32 Zeichen | leer: dann erzeugt das Gateway beim Start einen zufaelligen Schluessel |
| `EUREKA_URL` | Adresse von Eureka | `http://localhost:8761/eureka` |
| `SHOP_DB_URL`, `SHOP_DB_USER`, `SHOP_DB_PASSWORD` | Datenbank eines Services | lokale Entwicklungswerte |
| `SHOP_MONGO_URI` | MongoDB des Warenkorbs | `mongodb://localhost:27017/cartdb` |

Fuer einen festen Schluessel `.env.example` nach `.env` kopieren und einen Wert
eintragen. `.env` steht in `.gitignore` und kommt nicht ins Repository.

## Dokumentation

- [docs/architektur.md](docs/architektur.md) — Projektdefinition, Services, Skizze, Datenbankwahl
- [docs/testing.md](docs/testing.md) — Teststrategie, Bestelldurchlauf als Testfall, KI-Einsatz
- [docs/arbeitsweise.md](docs/arbeitsweise.md) — Aufgabenverteilung, Git-Workflow, Agent-Workflow
