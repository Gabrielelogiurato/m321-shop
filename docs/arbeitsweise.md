# Arbeitsweise

Modul 321, Aufgabe 12. Autoren: Gabriele Logiurato, Wellington Dias Santos.

Stand: Woche 13, 10.12.2026.

## Aufgabenverteilung

Wir haben das Projekt so geschnitten, dass jede Person ein in sich
geschlossenes Stück besitzt und wir uns nicht gegenseitig blockieren. Jede
Person hat genau ein Integrationsmuster, damit beide etwas davon haben:
Gabriele Feign mit Circuit Breaker, Wellington Kafka.

| Gabriele | Wellington |
|---|---|
| Repository-Gerüst, Parent-POM, Docker Compose | `order-service` mit Kafka-Producer |
| `eureka-server` | `inventory-service` mit Kafka-Consumer |
| `api-gateway` mit Routing und Anmeldung | Frontend |
| `product-service` | Modul `e2e-tests` |
| `cart-service` | Tests seiner Services |
| Tests seiner Services | `docs/testing.md`, `docs/arbeitsweise.md` |
| `docs/architektur.md`, `README.md` | `docs/aufgaben.md` |

Die einzige Kopplung ist der Vertrag `GET /carts/{userId}`, den der
`order-service` aufruft. Wellington kann ihn in seinen Tests mit WireMock
nachstellen und muss nicht warten, bis der `cart-service` fertig ist.

**Wie wir Aufgaben planen:** Wir führen die offenen Aufgaben in
[aufgaben.md](aufgaben.md) als Liste mit Zuständigkeit und Häkchen. Wer eine
Aufgabe anfängt, trägt sich ein; wer sie abschliesst, hakt sie ab. So sehen
wir beide, woran der andere gerade arbeitet, ohne nachfragen zu müssen. Eine
Datei im Repository statt ein Board irgendwo: Sie liegt beim Code und wird
mitversioniert.

## Git-Workflow

- **Eigene Identität.** Jede Person committet mit eigenem Namen und eigener
  E-Mail. Kein gemeinsames Konto, kein Sammel-Push von einem Gerät.
- **Feature-Branches.** Entwickelt wird auf `feature/<thema>`, zum Beispiel
  `feature/projektdefinition` oder `feature/order-service`. Direkt auf `main`
  wird nicht gepusht.
- **Pull Requests mit Review.** Jede Änderung geht über einen Pull Request,
  den die andere Person anschaut, bevor gemerged wird.
- **Kein Squash über fremde Commits**, kein Force-Push auf `main`, keine
  rückdatierten Commits.
- **Kleine Commits.** Lieber mehrere nachvollziehbare Schritte als ein grosser
  Commit kurz vor der Abgabe.

**Commit-Konvention:** Conventional Commits, Beschreibung auf Deutsch.

```
feat(gateway): Anmeldung mit JWT umsetzen
test(cart): Fallback des Circuit Breakers prüfen
docs(architektur): Datenbankwahl begründen
fix(cart): items-Feld für Spring Data MongoDB beschreibbar machen
```

Bei Pair-Programming benutzen wir den Trailer:

```
Co-authored-by: Vorname Nachname <mail@example.com>
```

## Einsatz von KI-Agenten

Wir arbeiten mit **Claude Code** als Agent im Repository. Der Agent schreibt
Code, wir entscheiden und prüfen.

1. **Zuerst die Analyse.** Vor jeder Änderung liest der Agent den bestehenden
   Stand: welche Services es gibt, welche Konventionen gelten, was schon
   getestet ist. So entstehen keine Doppelspurigkeiten.
2. **Ein Thema pro Durchgang.** Wir geben dem Agenten eine abgegrenzte
   Aufgabe, zum Beispiel «Warenkorb inklusive Tests», nicht «bau den Shop».
3. **Test zuerst bei Fachlogik.** Der Agent schreibt zuerst den Test, lässt
   ihn rot laufen und zeigt uns die Ausgabe. Erst danach entsteht die
   Umsetzung.
4. **Getrennte Bereiche.** Jede Person lässt den Agenten nur im eigenen
   Bereich arbeiten. Was die andere Person betrifft, wird vorbereitet und
   übergeben, nie unter fremdem Namen committet.
5. **Nichts ungelesen übernehmen.** Was wir nicht erklären können, kommt nicht
   in einen Commit. Im Code-Gespräch gibt es weder Internet noch KI.

Dass wir den Agenten einsetzen, halten wir offen fest. Welche Teile mit seiner
Hilfe entstanden sind und mit welchen Tests wir sie geprüft haben, steht in
[testing.md](testing.md).

## Qualitätssicherung, bevor etwas auf `main` landet

| Schritt | Was wir prüfen |
|---|---|
| 1. Tests laufen | `./mvnw verify` ist grün, lokal und beim anderen |
| 2. Assertions lesen | Prüft der Test wirklich das Verhalten, oder nur, dass ein Mock aufgerufen wurde? |
| 3. Grenzfälle da? | Normalfall allein genügt nicht, die Liste steht in `testing.md` |
| 4. Gegenprobe | Absichtlicher Fehler in der Fachlogik: Wird ein Test rot? Wenn nicht, fehlt ein Test |
| 5. Gegenseitiges Review | Die andere Person liest den Pull Request und stellt Fragen zum Code |
| 6. Erklärbar? | Wer den Code nicht erklären kann, merged ihn nicht |

Ändert jemand einen bestehenden Test, damit er grün wird, braucht das eine
Begründung in der Commit-Nachricht und in `testing.md`. Ohne Begründung nehmen
wir die Änderung zurück.
