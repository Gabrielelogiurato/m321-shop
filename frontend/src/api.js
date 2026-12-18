// Alle Aufrufe gehen an das Gateway, nie direkt an einen Service. Im Browser
// ist das derselbe Host, weil nginx beziehungsweise der Vite-Proxy die
// API-Pfade weiterleitet.

const BENUTZER_SCHLUESSEL = "shop.benutzer";

export function gespeicherterBenutzer() {
  return localStorage.getItem(BENUTZER_SCHLUESSEL);
}

export function benutzerSpeichern(benutzer) {
  localStorage.setItem(BENUTZER_SCHLUESSEL, benutzer);
}

async function anfrage(pfad, optionen = {}) {
  const benutzer = gespeicherterBenutzer();
  const kopfzeilen = {
    "Content-Type": "application/json",
    ...(optionen.headers || {}),
  };

  // In Woche 14 schickt das Frontend die Benutzer-Id selbst mit. Ab Woche 15
  // setzt das Gateway sie nach der Anmeldung und verwirft, was von hier
  // kommt. Der Vertrag bleibt derselbe.
  if (benutzer) {
    kopfzeilen["X-User-Id"] = benutzer;
  }

  const antwort = await fetch(pfad, { ...optionen, headers: kopfzeilen });

  if (!antwort.ok) {
    const koerper = await antwort.json().catch(() => ({}));
    throw new Error(koerper.message || `Fehler ${antwort.status}`);
  }
  return antwort.status === 204 ? null : antwort.json();
}

export const api = {
  produkte: () => anfrage("/products"),

  warenkorb: (benutzer) => anfrage(`/carts/${benutzer}`),

  inDenWarenkorb: (benutzer, productId, quantity) =>
    anfrage(`/carts/${benutzer}/items`, {
      method: "POST",
      body: JSON.stringify({ productId, quantity }),
    }),

  ausDemWarenkorb: (benutzer, productId) =>
    anfrage(`/carts/${benutzer}/items/${productId}`, { method: "DELETE" }),

  bestellen: () => anfrage("/orders", { method: "POST" }),

  bestellungen: () => anfrage("/orders"),

  reservierung: (orderId) => anfrage(`/inventory/reservations/${orderId}`),
};
