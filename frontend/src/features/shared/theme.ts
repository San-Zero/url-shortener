// The colour theme the user chose: light, dark, or whatever the system uses. The class "dark" on
// <html> switches the CSS tokens (index.css). public/theme-init.js applies the stored choice before
// the first paint; this module keeps it applied while the page runs. Same pattern as toasts.ts.

export type Theme = "light" | "dark" | "system";

// Shared with public/theme-init.js.
const STORAGE_KEY = "theme";
const DARK_QUERY = "(prefers-color-scheme: dark)";

let theme: Theme = readStoredTheme();
const listeners = new Set<() => void>();

function readStoredTheme(): Theme {
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    return stored === "light" || stored === "dark" ? stored : "system";
  } catch {
    return "system";
  }
}

// jsdom has no matchMedia; without it the system counts as light.
function systemIsDark(): boolean {
  return typeof window.matchMedia === "function" && window.matchMedia(DARK_QUERY).matches;
}

export function applyTheme() {
  document.documentElement.classList.toggle(
    "dark",
    theme === "dark" || (theme === "system" && systemIsDark()),
  );
}

export function setTheme(next: Theme) {
  theme = next;
  try {
    if (next === "system") {
      localStorage.removeItem(STORAGE_KEY);
    } else {
      localStorage.setItem(STORAGE_KEY, next);
    }
  } catch {
    // Not stored: the choice lasts until the page is reloaded.
  }
  applyTheme();
  for (const listener of listeners) {
    listener();
  }
}

export function getTheme(): Theme {
  return theme;
}

export function subscribeToTheme(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

// Follows the system when it switches with the page open (shadcn's documented ThemeProvider reads
// it only once). applyTheme looks at the system only while the choice is "system", so an explicit
// light or dark stays as it is. Called once, from main.tsx.
export function followSystemTheme() {
  if (typeof window.matchMedia !== "function") {
    return;
  }
  window.matchMedia(DARK_QUERY).addEventListener("change", applyTheme);
}
