import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react()],
  // The security policy allows files from this site only, not ones embedded as data.
  build: { assetsInlineLimit: 0 },
  server: {
    // While developing, the pages run on port 5173 and the server on 8080.
    proxy: { "/api": "http://localhost:8080", "/oauth2": "http://localhost:8080", "/login/oauth2": "http://localhost:8080" },
  },
});
