export default function Katalog({ produkte, aufHinzufuegen }) {
  if (produkte.length === 0) {
    return <p className="hinweis">Der Katalog ist leer.</p>;
  }

  return (
    <section>
      <h2>Katalog</h2>
      <ul className="liste">
        {produkte.map((produkt) => (
          <li key={produkt.id} className="zeile">
            <div>
              <strong>{produkt.name}</strong>
              <div className="klein">{produkt.description}</div>
            </div>
            <div className="rechts">
              <span className="preis">{produkt.price.toFixed(2)}</span>
              {/* Ohne Anmeldung kein Warenkorb — der Katalog bleibt aber lesbar. */}
              {aufHinzufuegen ? (
                <button onClick={() => aufHinzufuegen(produkt.id)}>
                  In den Warenkorb
                </button>
              ) : (
                <span className="klein">zum Kaufen anmelden</span>
              )}
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
