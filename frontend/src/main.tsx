import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router";
import { restoreSession } from "./api/client";
import "./index.css";
import App from "./App.tsx";
import { followSystemTheme } from "./features/shared/theme";

// Once per page load, before the first render: a reload clears the access token and leaves only
// the refresh cookie. Started here, not in a component, so it runs once per load whatever mounts.
void restoreSession();
followSystemTheme();

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>,
);
