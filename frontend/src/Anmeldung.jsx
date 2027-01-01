import { useState } from "react";

/**
 * Die Anmeldemaske. Erscheint, solange kein gültiges Token vorliegt.
 *
 * Der Katalog ist auch ohne Anmeldung lesbar — alles andere nicht.
 */
export default function Anmeldung({ aufAnmelden, fehler }) {
  const [benutzer, setBenutzer] = useState("");
  const [passwort, setPasswort] = useState("");
  const [laeuft, setLaeuft] = useState(false);

  async function absenden(ereignis) {
    ereignis.preventDefault();
    setLaeuft(true);
    try {
      await aufAnmelden(benutzer, passwort);
    } finally {
      setLaeuft(false);
    }
  }

  return (
    <section className="anmeldung">
      <h2>Anmelden</h2>

      <form onSubmit={absenden}>
        <label>
          Benutzername
          <input
            value={benutzer}
            onChange={(e) => setBenutzer(e.target.value)}
            autoComplete="username"
            required
          />
        </label>

        <label>
          Passwort
          <input
            type="password"
            value={passwort}
            onChange={(e) => setPasswort(e.target.value)}
            autoComplete="current-password"
            required
          />
        </label>

        {fehler && <p className="fehler">{fehler}</p>}

        <button className="haupt" type="submit" disabled={laeuft}>
          {laeuft ? "Einen Moment …" : "Anmelden"}
        </button>
      </form>

      <p className="klein">
        Demo-Zugangsdaten für die lokale Vorführung: <code>anna / anna123</code>,{" "}
        <code>bruno / bruno123</code>, <code>admin / admin123</code>
      </p>
    </section>
  );
}
