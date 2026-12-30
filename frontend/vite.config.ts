import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// Set when the server runs in another container.
const server = process.env.API_URL ?? "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  // The security policy allows files from this site only, not ones embedded as data.
  build: { assetsInlineLimit: 0 },
  server: {
    // While developing, the pages run on port 5173 and the server on 8080, unless API_URL says otherwise.
    proxy: { "/api": server, "/oauth2": server, "/login/oauth2": server },
  },
});
