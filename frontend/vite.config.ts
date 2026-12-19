import { fileURLToPath } from "node:url";
import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import { defineConfig, loadEnv } from "vite";

// VITE_API_BASE_URL is written into the bundle at build time. A missing value
// still builds (the bundle then calls "undefined/api/..."), so fail here instead,
// where `pnpm dev` and CI's `pnpm build` stop before anything is served.
function checkApiBaseUrl(value: string | undefined): void {
  if (!value) {
    throw new Error("VITE_API_BASE_URL is not set: see .env.development / .env.production");
  }
  let origin: string;
  try {
    origin = new URL(value).origin;
  } catch {
    throw new Error(`VITE_API_BASE_URL is not a URL: "${value}"`);
  }
  // Origin only: a path or a trailing slash makes requests go to "//api/...".
  if (origin !== value) {
    throw new Error(`VITE_API_BASE_URL must be an origin like "${origin}", got "${value}"`);
  }
}

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  checkApiBaseUrl(loadEnv(mode, process.cwd(), "VITE_").VITE_API_BASE_URL);

  return {
    plugins: [react(), tailwindcss()],
    resolve: {
      alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) },
    },
    server: {
      // The default host 'localhost' binds only [::1] under WSL2, which a Windows browser cannot
      // reach (it times out). Still open http://localhost:5173: 127.0.0.1 is another origin for
      // CORS and another site for the refresh cookie.
      host: "127.0.0.1",
      // The backend's CORS allow-list names this exact origin (APP_CORS_ALLOWED_ORIGINS
      // in .env.example). Without strictPort a busy 5173 moves the page to 5174 and
      // every API call fails with a CORS error instead of the server refusing to start.
      port: 5173,
      strictPort: true,
    },
  };
});
