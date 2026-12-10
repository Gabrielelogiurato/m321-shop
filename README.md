# Shop als Microservices

Modul 321, Aufgabe 12: Praktische Umsetzungsarbeit Shop.

**Autoren:** Gabriele Logiurato, Wellington Dias Santos

Ein kleiner Online-Shop, aufgeteilt in mehrere Services. Eine Kundin meldet
sich am Gateway an, stöbert im Katalog, legt Produkte in den Warenkorb und
bestellt. Die Bestellung löst über Kafka eine Reservierung im Lager aus.

## Stand

Das Projekt ist in Woche 13: Die Idee, die Services, die Architekturskizze
und der Bestelldurchlauf stehen. Die Umsetzung beginnt in Woche 14.

| Woche | Was dazukommt |
|---|---|
| 13 (jetzt) | Projektdefinition, Architekturskizze, Bestelldurchlauf als Testfall, Arbeitsweise |
| 14 | Services, Datenbanken, Swagger, erste Unit- und Integrationstests |
| 15 | Authentisierung am Gateway, geschützte Endpunkte |
| 16 | Monitoring, End-to-End-Test, alles grün |

## Geplanter Aufbau

| Modul | Port | Aufgabe | Datenbank |
|---|---|---|---|
| `eureka-server` | 8761 | Service Discovery | — |
| `api-gateway` | 8080 | Einstiegspunkt und Routing | — |
| `product-service` | 8081 | Produktkatalog | PostgreSQL |
| `cart-service` | 8082 | Warenkorb | MongoDB |
| `order-service` | 8083 | Bestellungen | PostgreSQL |
| `inventory-service` | 8084 | Lagerbestand | PostgreSQL |
| `frontend` | 3000 | Oberfläche | — |

## Dokumentation

Die gesamte Dokumentation liegt als Markdown im Repository.

| Datei | Inhalt |
|---|---|
| [docs/architektur.md](docs/architektur.md) | Projektdefinition, Services, Architekturskizze, geplante Datenbanken, Entscheide |
| [docs/testing.md](docs/testing.md) | Teststrategie und der Bestelldurchlauf als Testfall |
| [docs/arbeitsweise.md](docs/arbeitsweise.md) | Aufgabenverteilung, Git-Workflow, Einsatz von KI-Agenten |
| [docs/aufgaben.md](docs/aufgaben.md) | Offene und erledigte Aufgaben mit Zuständigkeit |

## Voraussetzungen

- Java 17 (für Spring Boot 3.5 nötig; ein neueres JDK als Standard kann Probleme machen)
- Docker mit laufendem Daemon
- Kein Maven nötig, das Projekt bringt den Wrapper `./mvnw` mit

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

## Starten

Noch gibt es nichts zu starten — die Services entstehen ab Woche 14. Dann
steht hier die Startanleitung mit `docker compose up` und den Befehlen für
alle Tests und den End-to-End-Test.

Das Projektgerüst lässt sich schon jetzt prüfen:

```bash
./mvnw validate
```
