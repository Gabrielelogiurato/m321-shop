// Alle Aufrufe gehen an das Gateway, nie direkt an einen Service. Im Browser
// ist das derselbe Host, weil nginx beziehungsweise der Vite-Proxy die
// API-Pfade weiterleitet.

const TOKEN_SCHLUESSEL = "shop.token";
const BENUTZER_SCHLUESSEL = "shop.benutzer";
const ROLLEN_SCHLUESSEL = "shop.rollen";

export function gespeicherterZugang() {
  const token = localStorage.getItem(TOKEN_SCHLUESSEL);
  const benutzer = localStorage.getItem(BENUTZER_SCHLUESSEL);
  if (!token || !benutzer) {
    return null;
  }
  return {
    token,
    benutzer,
    rollen: JSON.parse(localStorage.getItem(ROLLEN_SCHLUESSEL) ?? "[]"),
  };
}

export function zugangSpeichern(token, benutzer, rollen) {
  localStorage.setItem(TOKEN_SCHLUESSEL, token);
  localStorage.setItem(BENUTZER_SCHLUESSEL, benutzer);
  localStorage.setItem(ROLLEN_SCHLUESSEL, JSON.stringify(rollen ?? []));
}

export function zugangLoeschen() {
  localStorage.removeItem(TOKEN_SCHLUESSEL);
  localStorage.removeItem(BENUTZER_SCHLUESSEL);
  localStorage.removeItem(ROLLEN_SCHLUESSEL);
}

async function anfrage(pfad, optionen = {}) {
  const zugang = gespeicherterZugang();
  const kopfzeilen = {
    "Content-Type": "application/json",
    ...(optionen.headers || {}),
  };

  // Das Token gehört in jede Anfrage. Die Benutzer-Id schicken wir bewusst
  // NICHT mit: Die setzt das Gateway selbst, nachdem es das Token geprüft
  // hat. Alles, was wir hier mitschicken würden, würde es ohnehin verwerfen.
  if (zugang) {
    kopfzeilen.Authorization = `Bearer ${zugang.token}`;
  }

  const antwort = await fetch(pfad, { ...optionen, headers: kopfzeilen });

  // Ohne Token ist 401 ein falsches Login; dann gilt die Meldung des Gateways.
  if (antwort.status === 401 && zugang) {
    // Token abgelaufen oder ungültig. Abmelden statt eine kaputte Seite
    // zeigen — nach einer Stunde läuft das Token ab.
    zugangLoeschen();
    throw new Error("Bitte neu anmelden.");
  }
  if (antwort.status === 403) {
    throw new Error("Dafür fehlt dir die Berechtigung.");
  }
  if (!antwort.ok) {
    const koerper = await antwort.json().catch(() => ({}));
    throw new Error(koerper.message || `Fehler ${antwort.status}`);
  }
  return antwort.status === 204 ? null : antwort.json();
}

export const api = {
  anmelden: (username, password) =>
    anfrage("/auth/login", {
      method: "POST",
      body: JSON.stringify({ username, password }),
    }),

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
