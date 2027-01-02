# Aufgabenliste

Modul 321, Aufgabe 12. Stand: Woche 16, 01.01.2027.

Wer eine Aufgabe anfängt, trägt sich ein; wer sie abschliesst, hakt sie ab.

## Woche 13: Projekt definieren

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | Services gewählt und Aufgaben festgelegt | Gabriele |
| [x] | Architekturskizze mit Services, Datenbanken, Gateway, Eureka und Kafka-Topic | Gabriele |
| [x] | Idee und Bestelldurchlauf beschrieben | Gabriele |
| [x] | Git-Repository angelegt, Ordner `docs/` | Gabriele |
| [x] | `README.md` mit Autoren und geplantem Aufbau | Gabriele |
| [x] | Bestelldurchlauf als Testfall (`docs/testing.md`) | Wellington |
| [x] | Arbeits- und KI-Konzept (`docs/arbeitsweise.md`) | Wellington |
| [x] | Diese Aufgabenliste | Wellington |
| [x] | Lehrperson hat Leserechte (Repository ist öffentlich) | Gabriele |
| [x] | Wellington als Mitarbeiter einladen | Gabriele |

## Woche 14: Architektur, Datenbanken, Swagger, erste Tests

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | `eureka-server` | Gabriele |
| [x] | `api-gateway` mit Routen zu allen vier Services | Gabriele |
| [x] | `product-service` mit PostgreSQL | Gabriele |
| [x] | `cart-service` mit MongoDB | Gabriele |
| [x] | Feign `cart-service` → `product-service` mit Circuit Breaker | Gabriele |
| [x] | Datenbanken starten per Docker Compose | Gabriele |
| [x] | Ausführliche Begründung der Datenbankwahl | Gabriele |
| [x] | Swagger in seinen Services | Gabriele |
| [x] | Unit- und Integrationstests seiner Services | Gabriele |
| [x] | `order-service` mit PostgreSQL und Swagger | Wellington |
| [x] | `inventory-service` mit PostgreSQL und Swagger | Wellington |
| [x] | Kafka-Topic `orders.created` zwischen beiden | Wellington |
| [x] | Unit- und Integrationstests seiner Services | Wellington |
| [x] | Frontend | Wellington |

## Woche 15: Authentisierung und geschützte Endpunkte

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | Anmeldung am Gateway, Token ausstellen und prüfen | Gabriele |
| [x] | Security-Konfiguration mit Rollen und Pfadregeln | Gabriele |
| [x] | Identität an die Services weitergeben, gefälschte Angaben verwerfen | Gabriele |
| [x] | Tests: gültiges, ungültiges, fehlendes und abgelaufenes Token | Gabriele |
| [x] | `order-service` liest die Identität aus der Kopfzeile statt aus dem Körper | Wellington |
| [x] | Schreibende Endpunkte im Lager nur für die Rolle ADMIN | Wellington |
| [x] | Tests für die geschützten Endpunkte seiner Services | Wellington |

## Woche 16: Monitoring und Integration

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | Actuator in Gabrieles Services | Gabriele |
| [ ] | Actuator in Wellingtons Services | Wellington |
| [x] | Prometheus | Gabriele |
| [x] | Grafana | Gabriele |
| [ ] | End-to-End-Test für den Bestelldurchlauf | Wellington |
| [ ] | Alle Tests grün, auch offline geprüft | beide |
| [ ] | JaCoCo-Abdeckung in `docs/testing.md` nachtragen | beide |
| [ ] | Startanleitung und Dokumentation final prüfen | beide |

## Abgabe

| Status | Aufgabe | Wer |
|---|---|---|
| [ ] | Letzter Push auf `main` bis 05.01.2027, 23:59 | beide |
| [ ] | Tag `abgabe` gesetzt und gepusht | Gabriele |
| [ ] | Zugriff der Lehrperson bleibt bis zur definitiven Note bestehen | Gabriele |
