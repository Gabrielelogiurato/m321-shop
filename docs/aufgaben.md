# Aufgabenliste

Stand: 08.12.2026. Wer eine Aufgabe anfaengt, traegt sich ein; wer sie
abschliesst, hakt sie ab.

## Woche 13: Projekt definieren

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | Services gewaehlt und Aufgaben festgelegt | Gabriele |
| [x] | Architekturskizze (`docs/architektur.md`) | Gabriele |
| [x] | Idee und Bestelldurchlauf beschrieben | Gabriele |
| [x] | Bestelldurchlauf als Testfall (`docs/testing.md`) | Gabriele |
| [x] | Git-Repository angelegt, Ordner `docs/` | Gabriele |
| [x] | Arbeits- und KI-Konzept (`docs/arbeitsweise.md`) | Gabriele |
| [ ] | Lehrperson mit Leserechten einladen | Gabriele |
| [ ] | Wellington als Mitarbeiter einladen | Gabriele |

## Woche 14: Architektur, Datenbanken, Swagger, erste Tests

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | Parent-POM, Maven-Wrapper, `.gitignore` | Gabriele |
| [x] | `eureka-server` | Gabriele |
| [x] | `api-gateway` mit Routen zu allen vier Services | Gabriele |
| [x] | `product-service` mit PostgreSQL | Gabriele |
| [x] | `cart-service` mit MongoDB | Gabriele |
| [x] | Feign `cart-service` → `product-service` | Gabriele |
| [x] | Circuit Breaker mit Fallback | Gabriele |
| [x] | Swagger in `product-service`, `cart-service`, `api-gateway` | Gabriele |
| [x] | Datenbanken starten per Docker Compose | Gabriele |
| [x] | Begruendung der Datenbankwahl | Gabriele |
| [x] | Unit- und Integrationstests Gabrieles Services | Gabriele |
| [ ] | `order-service` mit PostgreSQL und Swagger | Wellington |
| [ ] | `inventory-service` mit PostgreSQL und Swagger | Wellington |
| [ ] | Kafka-Topic `orders.created` zwischen beiden | Wellington |
| [ ] | Unit- und Integrationstests beider Services | Wellington |
| [ ] | Frontend (React) | Wellington |

## Woche 15: Authentisierung und geschuetzte Endpunkte

| Status | Aufgabe | Wer |
|---|---|---|
| [x] | JWT ausstellen und pruefen (`JwtService`) | Gabriele |
| [x] | `POST /auth/login`, `GET /auth/me` | Gabriele |
| [x] | Security-Konfiguration mit Rollen und Pfadregeln | Gabriele |
| [x] | Nur der eigene Warenkorb (`CartOwnerAuthorizationManager`) | Gabriele |
| [x] | Identitaet als `X-User-Id` an die Services weitergeben | Gabriele |
| [x] | Gefaelschte `X-User-Id` verwerfen | Gabriele |
| [x] | Tests: gueltiges, ungueltiges, fehlendes, abgelaufenes Token | Gabriele |
| [x] | Tests: 401 gegen 403, Rollen, fremder Warenkorb | Gabriele |
| [ ] | `order-service` liest `X-User-Id` statt Benutzer im Body | Wellington |
| [ ] | `inventory-service` schreibende Endpunkte nur fuer ADMIN | Wellington |
| [ ] | Tests fuer die geschuetzten Endpunkte beider Services | Wellington |

## Woche 16: Monitoring und Integration

| Status | Aufgabe | Wer |
|---|---|---|
| [ ] | Actuator in allen Services | offen |
| [ ] | Prometheus | offen |
| [ ] | Grafana | offen |
| [ ] | End-to-End-Test fuer den Bestelldurchlauf | Wellington |
| [ ] | Alle Tests gruen, auch offline geprueft | beide |
| [ ] | JaCoCo-Zahlen in `docs/testing.md` nachtragen | beide |
| [ ] | Startanleitung und Dokumentation final pruefen | beide |

## Abgabe

| Status | Aufgabe | Wer |
|---|---|---|
| [ ] | Letzter Push auf `main` bis 05.01.2027, 23:59 | beide |
| [ ] | Tag `abgabe` gesetzt und gepusht | Gabriele |
