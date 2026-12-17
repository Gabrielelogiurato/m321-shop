export default function Bestellungen({ bestellungen }) {
  if (bestellungen.length === 0) {
    return (
      <section>
        <h2>Bestellungen</h2>
        <p className="hinweis">Noch keine Bestellung.</p>
      </section>
    );
  }

  return (
    <section>
      <h2>Bestellungen</h2>
      <ul className="liste">
        {bestellungen.map((bestellung) => (
          <li key={bestellung.id} className="zeile">
            <div>
              <strong>Bestellung {bestellung.id}</strong>
              <div className="klein">
                {bestellung.items.length} Position(en) &middot;{" "}
                {new Date(bestellung.createdAt).toLocaleString("de-CH")}
              </div>
            </div>
            <div className="rechts">
              <span className="status">{bestellung.status}</span>
              <span className="preis">{bestellung.total.toFixed(2)}</span>
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
