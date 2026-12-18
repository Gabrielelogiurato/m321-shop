import { useEffect, useState } from "react";
import { api, benutzerSpeichern, gespeicherterBenutzer } from "./api.js";
import Katalog from "./Katalog.jsx";
import Warenkorb from "./Warenkorb.jsx";
import Bestellungen from "./Bestellungen.jsx";

// In Woche 14 gibt es noch keine Anmeldung. Man wählt einfach, als wer man
// unterwegs ist. In Woche 15 wird daraus eine richtige Anmeldemaske.
const BENUTZER = ["anna", "bruno"];

export default function App() {
  const [benutzer, setBenutzer] = useState(gespeicherterBenutzer() ?? BENUTZER[0]);
  const [produkte, setProdukte] = useState([]);
  const [warenkorb, setWarenkorb] = useState(null);
  const [bestellungen, setBestellungen] = useState([]);
  const [fehler, setFehler] = useState(null);

  useEffect(() => {
    benutzerSpeichern(benutzer);
    ladeAlles();
  }, [benutzer]);

  async function ladeAlles() {
    try {
      setFehler(null);
      const [katalog, korb, liste] = await Promise.all([
        api.produkte(),
        api.warenkorb(benutzer),
        api.bestellungen(),
      ]);
      setProdukte(katalog);
      setWarenkorb(korb);
      setBestellungen(liste);
    } catch (problem) {
      setFehler(problem.message);
    }
  }

  async function mitFehlerbehandlung(arbeit) {
    try {
      setFehler(null);
      await arbeit();
      await ladeAlles();
    } catch (problem) {
      setFehler(problem.message);
    }
  }

  const hinzufuegen = (productId) =>
    mitFehlerbehandlung(() => api.inDenWarenkorb(benutzer, productId, 1));

  const entfernen = (productId) =>
    mitFehlerbehandlung(() => api.ausDemWarenkorb(benutzer, productId));

  const bestellen = () => mitFehlerbehandlung(() => api.bestellen());

  return (
    <div className="seite">
      <header>
        <h1>Shop</h1>
        <label>
          Angemeldet als{" "}
          <select value={benutzer} onChange={(e) => setBenutzer(e.target.value)}>
            {BENUTZER.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
      </header>

      {fehler && <p className="fehler">{fehler}</p>}

      <main>
        <Katalog produkte={produkte} aufHinzufuegen={hinzufuegen} />
        <Warenkorb
          warenkorb={warenkorb}
          aufEntfernen={entfernen}
          aufBestellen={bestellen}
        />
        <Bestellungen bestellungen={bestellungen} />
      </main>
    </div>
  );
}
