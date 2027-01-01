import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Im Entwicklungsmodus leitet Vite die API-Pfade ans Gateway weiter. So
// ruft das Frontend immer denselben Host auf, egal ob lokal oder im
// Container, und es gibt kein CORS-Problem.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      "/auth": "http://localhost:8080",
      "/products": "http://localhost:8080",
      "/carts": "http://localhost:8080",
      "/orders": "http://localhost:8080",
      "/inventory": "http://localhost:8080",
    },
  },
});
