import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";

// The panel always calls /api/... on its own origin; the dev server forwards it to the backend chosen by the
// mode: `npm run dev` → .env.development (local), `npm run dev:stage` → .env.stage, `npm run dev:prod` → .env.prod.
// No CORS settings are needed on the backend.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, ".", "");
  const target = env.API_TARGET;
  if (!target) {
    throw new Error(`API_TARGET is empty for mode "${mode}". Set it in .env.${mode}.`);
  }
  return {
    plugins: [react()],
    define: {
      __API_TARGET__: JSON.stringify(target),
      __ENV_NAME__: JSON.stringify(env.ENV_NAME || mode),
    },
    server: {
      port: 5174,
      proxy: {
        "/api": { target, changeOrigin: true, secure: true },
      },
    },
  };
});
