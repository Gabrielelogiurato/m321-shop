import { useEffect, useState } from "react";
import { api, gespeicherterZugang, zugangLoeschen, zugangSpeichern } from "./api.js";
import Anmeldung from "./Anmeldung.jsx";
import Katalog from "./Katalog.jsx";
import Warenkorb from "./Warenkorb.jsx";
import Bestellungen from "./Bestellungen.jsx";

export default function App() {
  const [zugang, setZugang] = useState(gespeicherterZugang());
  const [produkte, setProdukte] = useState([]);
  const [warenkorb, setWarenkorb] = useState(null);
  const [bestellungen, setBestellungen] = useState([]);
  const [fehler, setFehler] = useState(null);

  // Der Katalog ist öffentlich und wird auch ohne Anmeldung geladen.
  useEffect(() => {
    api.produkte().then(setProdukte).catch((p) => setFehler(p.message));
  }, []);

  useEffect(() => {
    if (zugang) {
      ladeEigenes();
    } else {
      setWarenkorb(null);
      setBestellungen([]);
    }
  }, [zugang]);

  async function ladeEigenes() {
    try {
      setFehler(null);
      const [korb, liste] = await Promise.all([
        api.warenkorb(zugang.benutzer),
        api.bestellungen(),
      ]);
      setWarenkorb(korb);
      setBestellungen(liste);
    } catch (problem) {
      setFehler(problem.message);
      // Ist das Token abgelaufen, hat api.js es bereits gelöscht.
      if (!gespeicherterZugang()) {
        setZugang(null);
      }
    }
  }

  async function anmelden(benutzer, passwort) {
    try {
      setFehler(null);
      const antwort = await api.anmelden(benutzer, passwort);
      zugangSpeichern(antwort.token, antwort.username, antwort.roles);
      setZugang(gespeicherterZugang());
    } catch (problem) {
      setFehler(problem.message);
    }
  }

  function abmelden() {
    zugangLoeschen();
    setZugang(null);
    setFehler(null);
  }

  async function mitFehlerbehandlung(arbeit) {
    try {
      setFehler(null);
      await arbeit();
      await ladeEigenes();
    } catch (problem) {
      setFehler(problem.message);
      // Ist das Token abgelaufen, hat api.js es bereits gelöscht.
      if (!gespeicherterZugang()) {
        setZugang(null);
      }
    }
  }

  const hinzufuegen = (productId) =>
    mitFehlerbehandlung(() => api.inDenWarenkorb(zugang.benutzer, productId, 1));

  const entfernen = (productId) =>
    mitFehlerbehandlung(() => api.ausDemWarenkorb(zugang.benutzer, productId));

  const bestellen = () => mitFehlerbehandlung(() => api.bestellen());

  return (
    <div className="seite">
      <header>
        <h1>Shop</h1>
        {zugang && (
          <span className="rechts">
            <span className="klein">
              {zugang.benutzer}
              {zugang.rollen.includes("ADMIN") && " · ADMIN"}
            </span>
            <button onClick={abmelden}>Abmelden</button>
          </span>
        )}
      </header>

      {fehler && <p className="fehler">{fehler}</p>}

      <main>
        <Katalog
          produkte={produkte}
          aufHinzufuegen={zugang ? hinzufuegen : null}
        />

        {zugang ? (
          <>
            <Warenkorb
              warenkorb={warenkorb}
              aufEntfernen={entfernen}
              aufBestellen={bestellen}
            />
            <Bestellungen bestellungen={bestellungen} />
          </>
        ) : (
          <Anmeldung aufAnmelden={anmelden} fehler={null} />
        )}
      </main>
    </div>
  );
}
