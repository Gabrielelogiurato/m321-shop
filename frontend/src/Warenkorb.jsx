export default function Warenkorb({ warenkorb, aufEntfernen, aufBestellen }) {
  const positionen = warenkorb?.items ?? [];

  return (
    <section>
      <h2>Warenkorb</h2>

      {positionen.length === 0 ? (
        <p className="hinweis">Noch nichts drin.</p>
      ) : (
        <>
          <ul className="liste">
            {positionen.map((position) => (
              <li key={position.productId} className="zeile">
                <div>
                  <strong>{position.productName}</strong>
                  <div className="klein">
                    {position.quantity} &times; {position.unitPrice.toFixed(2)}
                  </div>
                </div>
                <div className="rechts">
                  <span className="preis">{position.subtotal.toFixed(2)}</span>
                  <button onClick={() => aufEntfernen(position.productId)}>
                    Entfernen
                  </button>
                </div>
              </li>
            ))}
          </ul>

          <p className="summe">Total: {warenkorb.total.toFixed(2)}</p>
          <button className="haupt" onClick={aufBestellen}>
            Bestellen
          </button>
        </>
      )}
    </section>
  );
}
